package checker;

import java.net.URI;

/** Decides which addresses belong to a site, and names each page by its path inside that site. */
record Site(URI start) {

    /** The folder the site lives in: "/" for most sites, "/new/" for https://example.com/new/ */
    String folder() {
        String path = start.getRawPath();
        return path.substring(0, path.lastIndexOf('/') + 1);
    }

    boolean contains(URI url) {
        return url.getHost() != null && host(url).equals(host(start)) && port(url) == port(start)
            && (path(url) + "/").startsWith(folder());
    }

    /** Two addresses with the same key are the same page: /about, /about/ and /about/index.html */
    String key(URI url) {
        String path = path(url);
        path = path.length() >= folder().length() ? path.substring(folder().length()) : "";
        path = path.replaceFirst("(^|/)index\\.(html?|php)$", "").replaceFirst("/+$", "");
        return "/" + path + (url.getRawQuery() == null ? "" : "?" + url.getRawQuery());
    }

    /** The address a page of the old site would have on this one. */
    URI at(String key) {
        return start.resolve(folder() + key.substring(1));
    }

    private static String path(URI url) {
        return url.getRawPath() == null || url.getRawPath().isEmpty() ? "/" : url.getRawPath();
    }

    private static String host(URI url) {
        return url.getHost().toLowerCase().replaceFirst("^www\\.", "");
    }

    // http and https count as the same site on their usual ports
    private static int port(URI url) {
        return url.getPort() == 80 || url.getPort() == 443 ? -1 : url.getPort();
    }
}
