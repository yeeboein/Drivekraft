package com.drivekraft;

import java.lang.reflect.Method;

/**
 * Minimal logger that works on every Minecraft version: uses SLF4J when present (1.18.2+), otherwise
 * Log4j (older versions), otherwise standard error. Messages use SLF4J style "{}" placeholders and an
 * optional trailing Throwable.
 */
public final class Log {
    private final Object target;
    private final Method info, warn, error;

    private Log(String name) {
        Object t = null;
        Method i = null, w = null, e = null;
        for (String[] api : new String[][]{{"org.slf4j.LoggerFactory", "getLogger", "org.slf4j.Logger"}, {"org.apache.logging.log4j.LogManager", "getLogger", "org.apache.logging.log4j.Logger"}}) {
            try {
                Class<?> factory = Class.forName(api[0]);
                t = factory.getMethod(api[1], String.class).invoke(null, name);
                Class<?> api2 = Class.forName(api[2]);
                i = api2.getMethod("info", String.class, Throwable.class);
                w = api2.getMethod("warn", String.class, Throwable.class);
                e = api2.getMethod("error", String.class, Throwable.class);
                break;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                t = null;
            }
        }
        target = t;
        info = i;
        warn = w;
        error = e;
    }

    public static Log get(String name) {
        return new Log(name);
    }

    public void info(String msg, Object... args) {
        log(info, "INFO", msg, args);
    }

    public void warn(String msg, Object... args) {
        log(warn, "WARN", msg, args);
    }

    public void error(String msg, Object... args) {
        log(error, "ERROR", msg, args);
    }

    private void log(Method m, String level, String msg, Object[] args) {
        Throwable thrown = args.length > 0 && args[args.length - 1] instanceof Throwable th ? th : null;
        StringBuilder sb = new StringBuilder();
        int argIndex = 0, from = 0, at;
        while ((at = msg.indexOf("{}", from)) >= 0) {
            sb.append(msg, from, at);
            sb.append(argIndex < args.length - (thrown != null ? 1 : 0) ? String.valueOf(args[argIndex++]) : "{}");
            from = at + 2;
        }
        sb.append(msg.substring(from));
        if (target != null) {
            try {
                m.invoke(target, sb.toString(), thrown);
                return;
            } catch (ReflectiveOperationException ignored) {
            }
        }
        System.err.println("[Drivekraft/" + level + "] " + sb);
        if (thrown != null) thrown.printStackTrace();
    }
}
