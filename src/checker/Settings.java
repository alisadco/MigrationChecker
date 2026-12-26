package checker;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The two sites and the limits, read from urls.txt. */
record Settings(URI oldSite, URI newSite, int maxPages, int delayMs) {

    static Settings read(Path file) throws IOException {
        if (!Files.exists(file)) throw new IllegalArgumentException("Can't find " + file.toAbsolutePath());
        String oldUrl = null, newUrl = null;
        int maxPages = 50, delayMs = 250;
        List<String> plain = new ArrayList<>();

        for (String raw : Files.readAllLines(file)) {
            String line = raw.replace("\uFEFF", "").strip();   // Notepad can add an invisible mark at the start
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("old=")) oldUrl = line.substring(4).strip();
            else if (line.startsWith("new=")) newUrl = line.substring(4).strip();
            else if (line.startsWith("max-pages=")) maxPages = number(line);
            else if (line.startsWith("delay-ms=")) delayMs = number(line);
            else plain.add(line);
        }
        // two bare addresses also work: the old site first, then the new one
        if (oldUrl == null && !plain.isEmpty()) oldUrl = plain.remove(0);
        if (newUrl == null && !plain.isEmpty()) newUrl = plain.remove(0);
        if (oldUrl == null || newUrl == null)
            throw new IllegalArgumentException(file + " needs two addresses: old=https://... and new=https://...");
        return new Settings(address(oldUrl), address(newUrl), Math.max(1, maxPages), Math.max(0, delayMs));
    }

    private static int number(String line) {
        try {
            return Integer.parseInt(line.substring(line.indexOf('=') + 1).strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("This line needs a whole number: " + line);
        }
    }

    private static URI address(String text) {
        try {
            URI uri = URI.create(text.contains("://") ? text : "https://" + text);
            if (uri.getHost() != null && uri.getScheme().matches("(?i)https?"))
                return uri.getRawPath().isEmpty() ? uri.resolve("/") : uri;
        } catch (IllegalArgumentException ignored) {
            // reported below
        }
        throw new IllegalArgumentException("Not a web address: " + text);
    }
}
