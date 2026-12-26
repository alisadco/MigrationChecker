package checker;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Requests addresses one at a time, with a pause between them, and follows redirects itself. */
class Fetcher {

    /** status is 0 when there was no answer; body is null unless the answer was a web page. */
    record Result(URI finalUrl, int status, byte[] body, String contentType, boolean redirected) {
        boolean ok() { return status >= 200 && status < 300; }
    }

    private static final int MAX_REDIRECTS = 8;
    private static final int MAX_PAGE_BYTES = 5_000_000;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final int delayMs;

    Fetcher(int delayMs) { this.delayMs = delayMs; }

    Result page(URI url) { return follow(url, "GET"); }

    /** Checks an address without downloading it. Some servers refuse HEAD, so a failure is tried again with GET. */
    Result check(URI url) {
        Result result = follow(url, "HEAD");
        return result.ok() ? result : follow(url, "GET");
    }

    private Result follow(URI url, String method) {
        URI current = url;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            try {
                Thread.sleep(delayMs);
                HttpRequest request = HttpRequest.newBuilder(current).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "MigrationChecker/1.0")
                    .method(method, HttpRequest.BodyPublishers.noBody()).build();
                HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream in = response.body()) {
                    String location = response.headers().firstValue("Location").orElse(null);
                    if (response.statusCode() / 100 == 3 && location != null) {
                        current = Links.resolve(current, location);
                        if (current == null) break;
                        continue;
                    }
                    String type = response.headers().firstValue("Content-Type").orElse("");
                    boolean html = type.toLowerCase().contains("html");
                    byte[] body = html && method.equals("GET") ? in.readNBytes(MAX_PAGE_BYTES) : null;
                    return new Result(current, response.statusCode(), body, type, hop > 0);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (IOException | IllegalArgumentException e) {
                break;
            }
        }
        return new Result(current == null ? url : current, 0, null, "", false);
    }
}
