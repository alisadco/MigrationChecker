package checker;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;

/** Serves demo/old and demo/new on this computer only. */
class DemoSites implements AutoCloseable {

    private final HttpServer oldSite, newSite;

    DemoSites(Path folder) throws IOException {
        oldSite = serve(folder.resolve("old"), 8081);
        newSite = serve(folder.resolve("new"), 8082);
    }

    private static HttpServer serve(Path folder, int port) throws IOException {
        Path root = folder.toAbsolutePath().normalize();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", exchange -> {
            try (exchange) { answer(exchange, root); }
        });
        server.start();
        return server;
    }

    private static void answer(HttpExchange exchange, Path root) throws IOException {
        String path = exchange.getRequestURI().getPath();
        Path redirects = root.resolve("redirects.txt");   // each line: /old-address /new-address
        if (Files.exists(redirects))
            for (String line : Files.readAllLines(redirects)) {
                String[] parts = line.strip().split("\\s+");
                if (parts.length == 2 && parts[0].equals(path)) {
                    exchange.getResponseHeaders().set("Location", parts[1]);
                    exchange.sendResponseHeaders(301, -1);
                    return;
                }
            }
        Path file = root.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
        if (!Files.isRegularFile(file)) file = file.resolveSibling(file.getFileName() + ".html");
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            exchange.sendResponseHeaders(404, -1);
            return;
        }
        byte[] body = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", file.toString().endsWith(".svg") ? "image/svg+xml" : "text/html; charset=utf-8");
        boolean head = exchange.getRequestMethod().equals("HEAD");
        exchange.sendResponseHeaders(200, head ? -1 : body.length);
        if (!head) exchange.getResponseBody().write(body);
    }

    @Override public void close() {
        oldSite.stop(0);
        newSite.stop(0);
    }
}
