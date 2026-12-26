package checker;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Finds the new version of each old page. */
class Matcher {

    enum How { SAME_ADDRESS, NOT_LINKED, REDIRECT, SIMILAR, MISSING }

    /** score is how alike the two pages are, from 0 to 1; only used for SIMILAR. */
    record Match(Page oldPage, Page newPage, How how, double score) {}

    private static final double ENOUGH = 0.45;

    private final Fetcher fetcher;

    Matcher(Fetcher fetcher) { this.fetcher = fetcher; }

    List<Match> match(Crawler.Crawl oldSite, Crawler.Crawl newSite) throws IOException {
        List<Match> matches = new ArrayList<>();
        List<Page> left = new ArrayList<>();
        Set<String> used = new HashSet<>();
        String home = newSite.site().key(newSite.site().start());
        // some sites answer "found" for every address, so finding one proves nothing there
        boolean alwaysFound = fetcher.page(newSite.site().at("/migration-checker-no-such-page")).ok();

        for (Page page : oldSite.pages().values()) {
            boolean isHome = page.key().equals(oldSite.site().key(oldSite.site().start()));
            Page same = newSite.pages().get(isHome ? home : page.key());
            if (same != null) {
                matches.add(new Match(page, same, How.SAME_ADDRESS, 1));
                used.add(same.key());
                continue;
            }
            // not found while crawling: ask the new site for the old address
            Fetcher.Result answer = fetcher.page(newSite.site().at(page.key()));
            if (answer.ok() && answer.body() != null && newSite.site().contains(answer.finalUrl())) {
                String key = newSite.site().key(answer.finalUrl());
                if (answer.redirected() && !key.equals(home) && !key.equals(page.key())) {
                    Page target = newSite.pages().get(key);
                    matches.add(new Match(page, target != null ? target : Page.parse(key, answer), How.REDIRECT, 1));
                    used.add(key);
                    continue;
                }
                if (key.equals(page.key()) && !alwaysFound) {
                    matches.add(new Match(page, Page.parse(key, answer), How.NOT_LINKED, 1));
                    continue;
                }
            }
            left.add(page);
        }

        // pair what's left by content, the most alike first
        List<Match> pairs = new ArrayList<>();
        for (Page a : left)
            for (Page b : newSite.pages().values()) {
                if (used.contains(b.key())) continue;
                double score = likeness(a, b);
                if (score >= ENOUGH) pairs.add(new Match(a, b, How.SIMILAR, score));
            }
        pairs.sort(Comparator.comparingDouble(Match::score).reversed());
        for (Match pair : pairs)
            if (left.contains(pair.oldPage()) && used.add(pair.newPage().key())) {
                matches.add(pair);
                left.remove(pair.oldPage());
            }
        for (Page page : left) matches.add(new Match(page, null, How.MISSING, 0));
        return matches;
    }

    static double likeness(Page a, Page b) {
        return 0.65 * overlap(words(a.text()), words(b.text()))
            + 0.25 * overlap(words(a.title() + " " + a.heading()), words(b.title() + " " + b.heading()))
            + 0.10 * overlap(words(a.key()), words(b.key()));
    }

    private static Set<String> words(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
            .filter(word -> word.length() > 2).collect(Collectors.toSet());
    }

    // shared words out of all words
    private static double overlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        long shared = a.stream().filter(b::contains).count();
        return (double) shared / (a.size() + b.size() - shared);
    }
}
