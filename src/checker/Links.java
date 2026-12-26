package checker;

import java.net.URI;

final class Links {
    private Links() {}

    /** Turns a link on a page into a full address without its #part. Null when it isn't a web link. */
    static URI resolve(URI page, String link) {
        String text = link.strip().replace(" ", "%20");
        int hash = text.indexOf('#');
        if (hash >= 0) text = text.substring(0, hash);
        if (text.startsWith("?")) text = page.getRawPath() + text;   // Java would drop the page name
        try {
            URI url = text.isEmpty() ? page : page.resolve(text).normalize();
            return url.getHost() != null && url.getScheme().matches("(?i)https?") ? url : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
