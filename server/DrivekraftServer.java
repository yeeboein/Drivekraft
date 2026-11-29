import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * Drivekraft self-hosted world server. One file, plain Java 21, no dependencies.
 *
 *   java DrivekraftServer.java --token YOUR_SECRET [--port 8765] [--dir ./drivekraft-data] [--max-mb 2048]
 *
 * Worlds are stored as .drivekraft files in --dir. Put it behind HTTPS (Caddy, nginx, a Cloudflare
 * tunnel...) if it is reachable from the internet. Drivekraft does not provide a hosted server.
 *
 * API (all requests need "Authorization: Bearer <token>"):
 *   GET    /api/ping
 *   GET    /api/worlds
 *   GET    /api/worlds/{id}
 *   PUT    /api/worlds/{id}?name=...    header X-Drivekraft-Base: <sha256>  -> 409 if the stored copy differs
 *   DELETE /api/worlds/{id}
 */
public class DrivekraftServer {
    private static Path dir;
    private static String token;
    private static long maxBytes;
    private static final Object LOCK = new Object();
    /** Wrong-token attempts per client address: blocked for 10 minutes after 10 failures. */
    private static final Map<String, long[]> FAILURES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int MAX_FAILURES = 10;
    private static final long BLOCK_MS = 10 * 60 * 1000;

    public static void main(String[] args) throws Exception {
        Map<String, String> opt = new HashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) opt.put(args[i].replaceFirst("^--", ""), args[i + 1]);
        int port = Integer.parseInt(opt.getOrDefault("port", env("DRIVEKRAFT_PORT", "8765")));
        dir = Paths.get(opt.getOrDefault("dir", env("DRIVEKRAFT_DIR", "drivekraft-data"))).toAbsolutePath();
        token = opt.getOrDefault("token", env("DRIVEKRAFT_TOKEN", ""));
        maxBytes = Long.parseLong(opt.getOrDefault("max-mb", env("DRIVEKRAFT_MAX_MB", "4096"))) * 1024 * 1024;
        if (token.length() < 16) {
            System.err.println("Refusing to start without a token of at least 16 characters: --token <secret> (or DRIVEKRAFT_TOKEN)");
            System.err.println("Tip: generate one with   openssl rand -hex 24");
            System.exit(1);
        }
        Files.createDirectories(dir);
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", DrivekraftServer::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Drivekraft server on port " + port + ", storing worlds in " + dir);
    }

    private static String env(String k, String def) {
        String v = System.getenv(k);
        return v == null || v.isBlank() ? def : v;
    }

    private static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            String client = ex.getRemoteAddress().getAddress().getHostAddress();
            long now = System.currentTimeMillis();
            long[] f = FAILURES.get(client);
            if (f != null && f[0] >= MAX_FAILURES && now - f[1] < BLOCK_MS) {
                send(ex, 429, "{\"error\":\"too many wrong tokens, try again later\"}");
                return;
            }
            String auth = Objects.requireNonNullElse(ex.getRequestHeaders().getFirst("Authorization"), "");
            if (!MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8), ("Bearer " + token).getBytes(StandardCharsets.UTF_8))) {
                FAILURES.compute(client, (k, v) -> v == null || now - v[1] >= BLOCK_MS ? new long[]{1, now} : new long[]{v[0] + 1, v[1]});
                if (FAILURES.get(client)[0] == MAX_FAILURES) System.out.println(Instant.now() + " blocking " + client + " for 10 minutes (wrong token)");
                send(ex, 401, "{\"error\":\"bad token\"}");
                return;
            }
            FAILURES.remove(client);
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            if (path.equals("/api/ping")) {
                send(ex, 200, "{\"ok\":true,\"server\":\"drivekraft\",\"version\":1}");
            } else if (path.equals("/api/worlds") && method.equals("GET")) {
                send(ex, 200, listJson());
            } else if (path.startsWith("/api/worlds/")) {
                String id = URLDecoder.decode(path.substring("/api/worlds/".length()), StandardCharsets.UTF_8);
                if (!id.matches("[A-Za-z0-9_-]{1,64}")) {
                    send(ex, 400, "{\"error\":\"bad id\"}");
                    return;
                }
                switch (method) {
                    case "GET" -> download(ex, id);
                    case "PUT" -> upload(ex, id);
                    case "DELETE" -> delete(ex, id);
                    default -> send(ex, 405, "{}");
                }
            } else {
                send(ex, 404, "{}");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Path file(String id) {
        return dir.resolve(id + ".drivekraft");
    }

    private static Path meta(String id) {
        return dir.resolve(id + ".properties");
    }

    private static Properties readMeta(String id) throws IOException {
        Properties p = new Properties();
        if (Files.exists(meta(id))) try (Reader r = Files.newBufferedReader(meta(id), StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return p;
    }

    private static String listJson() throws IOException {
        StringBuilder sb = new StringBuilder("[");
        try (Stream<Path> s = Files.list(dir)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".drivekraft")).sorted().toList()) {
                String id = f.getFileName().toString().replace(".drivekraft", "");
                Properties m = readMeta(id);
                if (sb.length() > 1) sb.append(',');
                sb.append(worldJson(id, m));
            }
        }
        return sb.append(']').toString();
    }

    private static String worldJson(String id, Properties m) throws IOException {
        return "{\"id\":" + q(id) + ",\"name\":" + q(m.getProperty("name", id)) + ",\"size\":" + Files.size(file(id))
                + ",\"modified\":" + m.getProperty("modified", "0") + ",\"sha256\":" + q(m.getProperty("sha256", "")) + "}";
    }

    private static void download(HttpExchange ex, String id) throws IOException {
        Path f = file(id);
        if (!Files.exists(f)) {
            send(ex, 404, "{}");
            return;
        }
        ex.getResponseHeaders().set("Content-Type", "application/octet-stream");
        ex.sendResponseHeaders(200, Files.size(f));
        try (OutputStream out = ex.getResponseBody()) {
            Files.copy(f, out);
        }
    }

    private static void upload(HttpExchange ex, String id) throws Exception {
        Map<String, String> query = query(ex.getRequestURI().getRawQuery());
        String name = query.getOrDefault("name", id).replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) name = id;
        if (name.length() > 100) name = name.substring(0, 100);
        Path tmp = dir.resolve(id + ".upload-" + UUID.randomUUID() + ".tmp");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        long total = 0;
        try (InputStream in = ex.getRequestBody(); OutputStream out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > maxBytes) throw new IOException("too large");
                md.update(buf, 0, n);
                out.write(buf, 0, n);
            }
        } catch (IOException e) {
            Files.deleteIfExists(tmp);
            send(ex, 413, "{\"error\":\"upload too large or interrupted\"}");
            return;
        }
        String sha = HexFormat.of().formatHex(md.digest());
        synchronized (LOCK) {
            Properties m = readMeta(id);
            String base = ex.getRequestHeaders().getFirst("X-Drivekraft-Base");
            String current = m.getProperty("sha256", "");
            if (base != null && !base.isEmpty() && !current.isEmpty() && !current.equals(base) && !current.equals(sha)) {
                Files.deleteIfExists(tmp);
                send(ex, 409, "{\"error\":\"conflict\"}");
                return;
            }
            Files.move(tmp, file(id), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            m.setProperty("name", name);
            m.setProperty("sha256", sha);
            m.setProperty("modified", Long.toString(System.currentTimeMillis()));
            try (Writer w = Files.newBufferedWriter(meta(id), StandardCharsets.UTF_8)) {
                m.store(w, "Drivekraft world");
            }
            System.out.println(Instant.now() + " saved " + name + " (" + total / 1024 + " KiB)");
            send(ex, 200, worldJson(id, m));
        }
    }

    private static void delete(HttpExchange ex, String id) throws IOException {
        synchronized (LOCK) {
            boolean existed = Files.deleteIfExists(file(id));
            Files.deleteIfExists(meta(id));
            send(ex, existed ? 200 : 404, "{}");
        }
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null) return m;
        for (String part : raw.split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0) m.put(URLDecoder.decode(part.substring(0, eq), StandardCharsets.UTF_8), URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    private static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    private static void send(HttpExchange ex, int code, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }
}
