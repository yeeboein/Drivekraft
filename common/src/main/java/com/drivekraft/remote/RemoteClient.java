package com.drivekraft.remote;

import com.drivekraft.config.DrivekraftConfig;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Talks to a self hosted Drivekraft server (see {@code server/DrivekraftServer.java}).
 * <pre>
 *   GET    /api/ping
 *   GET    /api/worlds              -> [{id,name,size,modified,sha256}]
 *   GET    /api/worlds/{id}         -> .drivekraft bytes
 *   PUT    /api/worlds/{id}?name=   <- .drivekraft bytes   (X-Drivekraft-Base: sha the upload is based on, 409 on conflict)
 *   DELETE /api/worlds/{id}
 * </pre>
 * Every request carries {@code Authorization: Bearer <token>}.
 */
public final class RemoteClient {
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER) // never forward the token somewhere else
            .build();

    public static class ConflictException extends IOException {
        public ConflictException() {
            super("The server copy changed since you downloaded it");
        }
    }

    private final String base;
    private final String token;

    public RemoteClient(String url, String token) {
        String u = url.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
        this.base = u;
        this.token = token == null ? "" : token.trim();
    }

    public static RemoteClient fromConfig() {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        if (!cfg.serverEnabled()) throw new IllegalStateException("No server configured");
        return new RemoteClient(cfg.serverUrl, cfg.serverToken);
    }

    /** Plain http is only allowed to this computer or the home network: the token would travel unencrypted. */
    private void checkTransport() throws IOException {
        URI uri = URI.create(base);
        if (!"http".equalsIgnoreCase(uri.getScheme())) return;
        String host = uri.getHost() == null ? "" : uri.getHost();
        try {
            java.net.InetAddress addr = java.net.InetAddress.getByName(host);
            if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress()) return;
        } catch (java.net.UnknownHostException ignored) {
        }
        throw new IOException("Use https:// for a server on the internet - with http:// your access token would be sent unencrypted");
    }

    private HttpRequest.Builder req(String path) throws IOException {
        checkTransport();
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).header("User-Agent", "Drivekraft");
        if (!token.isEmpty()) b.header("Authorization", "Bearer " + token);
        return b;
    }

    private static void check(HttpResponse<?> r) throws IOException {
        int c = r.statusCode();
        if (c == 409) throw new ConflictException();
        if (c == 401 || c == 403) throw new IOException("Server rejected the access token");
        if (c < 200 || c >= 300) throw new IOException("Server answered HTTP " + c);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public String ping() throws IOException, InterruptedException {
        HttpResponse<String> r = HTTP.send(req("/api/ping").timeout(Duration.ofSeconds(5)).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(r);
        return r.body();
    }

    public List<RemoteWorld> list() throws IOException, InterruptedException {
        HttpResponse<String> r = HTTP.send(req("/api/worlds").timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(r);
        List<RemoteWorld> list = GSON.fromJson(r.body(), new TypeToken<List<RemoteWorld>>() {}.getType());
        return list == null ? List.of() : list;
    }

    public void download(String id, Path out) throws IOException, InterruptedException {
        HttpResponse<Path> r = HTTP.send(req("/api/worlds/" + enc(id)).GET().build(), HttpResponse.BodyHandlers.ofFile(out));
        check(r);
    }

    /** Uploads a world. Returns the sha256 the server stored. */
    public String upload(String id, String name, Path file, String baseSha) throws IOException, InterruptedException {
        HttpRequest.Builder b = req("/api/worlds/" + enc(id) + "?name=" + enc(name))
                .header("Content-Type", "application/octet-stream")
                .PUT(HttpRequest.BodyPublishers.ofFile(file));
        if (baseSha != null && !baseSha.isEmpty()) b.header("X-Drivekraft-Base", baseSha);
        HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        check(r);
        RemoteWorld w = GSON.fromJson(r.body(), RemoteWorld.class);
        return w == null ? "" : w.sha256;
    }

    public void delete(String id) throws IOException, InterruptedException {
        HttpResponse<String> r = HTTP.send(req("/api/worlds/" + enc(id)).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        check(r);
    }
}
