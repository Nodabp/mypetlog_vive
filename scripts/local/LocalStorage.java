import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;

/** Development-only read-only image HTTP service, bound to loopback. */
class LocalStorage {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        Path uploads = Files.createDirectories(root.resolve("uploads")).toRealPath();
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 8090), 0);
        http.createContext("/", exchange -> {
            try {
                String path = exchange.getRequestURI().getPath();
                boolean head = "HEAD".equals(exchange.getRequestMethod());
                if (!head && !"GET".equals(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1); return;
                }
                if ("/health".equals(path)) { exchange.sendResponseHeaders(200, -1); return; }
                if (!path.startsWith("/uploads/")) { exchange.sendResponseHeaders(404, -1); return; }
                Path file = uploads.resolve(path.substring("/uploads/".length())).normalize();
                if (!file.startsWith(uploads) || !Files.isRegularFile(file)
                        || !file.toRealPath().startsWith(uploads)) {
                    exchange.sendResponseHeaders(404, -1); return;
                }
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                String type = name.endsWith(".jpg") || name.endsWith(".jpeg") ? "image/jpeg"
                        : name.endsWith(".png") ? "image/png" : name.endsWith(".gif") ? "image/gif"
                        : name.endsWith(".webp") ? "image/webp" : name.endsWith(".bmp") ? "image/bmp" : null;
                if (type == null) { exchange.sendResponseHeaders(404, -1); return; }
                exchange.getResponseHeaders().set("Content-Type", type);
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Cache-Control", "no-cache");
                exchange.sendResponseHeaders(200, head ? -1 : Files.size(file));
                if (!head) Files.copy(file, exchange.getResponseBody());
            } catch (Exception failure) {
                try { exchange.sendResponseHeaders(404, -1); } catch (Exception ignored) { }
            } finally { exchange.close(); }
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { http.stop(0); }));
        try { http.start(); }
        catch (Exception failure) { http.stop(0); throw failure; }
        System.out.println("Local image HTTP 127.0.0.1:8090 ready");
        new CountDownLatch(1).await();
    }
}
