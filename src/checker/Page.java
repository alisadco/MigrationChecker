package checker;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** What we keep from one web page. */
record Page(String key, URI url, String title, String heading, String description, boolean hiddenFromSearch,
            List<String> blocks, String text, Set<URI> images, int forms, Set<URI> links, boolean needsJavaScript) {

    private static final String BLOCKS = "p,li,h1,h2,h3,h4,h5,h6,td,th,blockquote,figcaption,dt,dd";

    static Page parse(String key, Fetcher.Result result) throws IOException {
        URI url = result.finalUrl();
        Document doc = Jsoup.parse(new ByteArrayInputStream(result.body()), charset(result.contentType()), url.toString());
        Element baseTag = doc.selectFirst("base[href]");
        URI base = baseTag == null ? null : Links.resolve(url, baseTag.attr("href"));
        if (base == null) base = url;

        Set<URI> links = new LinkedHashSet<>();
        for (Element a : doc.select("a[href]")) add(links, base, a.attr("href"));
        Set<URI> images = new LinkedHashSet<>();
        for (Element img : doc.select("img[src]")) add(images, base, img.attr("src"));

        Element heading = doc.selectFirst("h1");
        Element description = doc.selectFirst("meta[name=description]");
        boolean hidden = doc.select("meta[name=robots]").stream()
            .anyMatch(meta -> meta.attr("content").toLowerCase(Locale.ROOT).contains("noindex"));
        int forms = doc.select("form").size();
        boolean scripts = !doc.select("script").isEmpty();

        // menus and footers repeat on every page, so they would make all pages look alike
        doc.select("script,style,noscript,template,nav,body > header,body > footer").remove();
        List<String> blocks = doc.select(BLOCKS).stream()
            .filter(e -> e.select(BLOCKS).size() == 1)   // the innermost one, so nothing is counted twice
            .map(Element::text).filter(t -> !t.isBlank()).distinct().toList();
        String text = doc.body().text();

        return new Page(key, url, doc.title().strip(), heading == null ? "" : heading.text(),
            description == null ? "" : description.attr("content").strip(), hidden, blocks, text, images, forms, links,
            scripts && text.split("\\s+").length < 15);
    }

    private static void add(Set<URI> urls, URI base, String link) {
        URI url = Links.resolve(base, link);
        if (url != null) urls.add(url);
    }

    private static String charset(String contentType) {
        int at = contentType.toLowerCase(Locale.ROOT).indexOf("charset=");
        if (at < 0) return null;   // jsoup then looks inside the page
        String name = contentType.substring(at + 8).split(";")[0].replace("\"", "").strip();
        try {
            return java.nio.charset.Charset.isSupported(name) ? name : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
