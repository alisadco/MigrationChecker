package checker;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/** Starts at the homepage and follows links until it has seen the whole site or reached the page limit. */
class Crawler {

    /** pages by key; answers holds the result of every address we asked for, by key. */
    record Crawl(Site site, Map<String, Page> pages, Map<String, Fetcher.Result> answers, boolean reachedLimit) {}

    private final Fetcher fetcher;
    private final int maxPages;

    Crawler(Fetcher fetcher, int maxPages) {
        this.fetcher = fetcher;
        this.maxPages = maxPages;
    }

    Crawl crawl(URI start) throws IOException {
        Fetcher.Result home = fetcher.page(start);
        if (!home.ok() || home.body() == null)
            throw new IOException("Couldn't open " + start + (home.status() == 0 ? " (no answer)" : " (status " + home.status() + ")"));
        Site site = new Site(start);
        if (!site.contains(home.finalUrl()))
            throw new IOException(start + " sends visitors to " + home.finalUrl() + ". Put that address in urls.txt instead.");

        Map<String, Page> pages = new LinkedHashMap<>();
        Map<String, Fetcher.Result> answers = new HashMap<>();
        Set<String> seen = new HashSet<>();
        Queue<URI> waiting = new ArrayDeque<>();
        waiting.add(start);
        seen.add(site.key(start));

        while (!waiting.isEmpty() && pages.size() < maxPages) {
            URI url = waiting.remove();
            Fetcher.Result result = answers.isEmpty() ? home : fetcher.page(url);
            answers.put(site.key(url), result);
            if (!result.ok() || result.body() == null || !site.contains(result.finalUrl())) continue;

            String key = url.equals(start) ? site.key(start) : site.key(result.finalUrl());
            if (pages.containsKey(key)) continue;   // a redirect to a page we already have
            seen.add(key);
            Page page = Page.parse(key, result);
            pages.put(key, page);
            System.out.println("  " + pages.size() + ". " + key);
            for (URI link : page.links())
                if (site.contains(link) && seen.add(site.key(link))) waiting.add(link);
        }
        return new Crawl(site, pages, answers, !waiting.isEmpty());
    }
}
