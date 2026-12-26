package checker;

import static checker.Issue.Severity.HIGH;
import static checker.Issue.Severity.LOW;
import static checker.Issue.Severity.MEDIUM;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Turns the matched pages into a list of problems. */
class Comparer {

    private final Fetcher fetcher;
    private final List<Issue> issues = new ArrayList<>();

    Comparer(Fetcher fetcher) { this.fetcher = fetcher; }

    List<Issue> compare(List<Matcher.Match> matches, Crawler.Crawl newSite) {
        for (Matcher.Match match : matches) {
            Page before = match.oldPage(), after = match.newPage();
            switch (match.how()) {
                case MISSING -> add(HIGH, "Missing page", before.url(), "No page like this was found on the new site.",
                    before.title().isEmpty() ? List.of() : List.of("Title: " + before.title()));
                case SIMILAR -> add(HIGH, "No redirect", before.url(),
                    "This page seems to have moved, but its old address doesn't lead to the new one.",
                    List.of("New address: " + after.url(), "How alike they are: " + Math.round(match.score() * 100) + "%"));
                case NOT_LINKED -> add(MEDIUM, "Page not linked", after.url(),
                    "The page exists, but no link to it was found on the new site.", List.of());
                default -> { }
            }
            if (after != null) comparePages(before, after);
        }
        checkLinks(newSite);
        issues.sort(Comparator.comparing(Issue::severity).thenComparing(Issue::type).thenComparing(Issue::page));
        return issues;
    }

    private void comparePages(Page before, Page after) {
        URI url = after.url();
        if (after.hiddenFromSearch() && !before.hiddenFromSearch())
            add(HIGH, "Hidden from search", url, "The new page tells search engines not to list it (noindex).", List.of());
        if (!same(before.title(), after.title()))
            add(MEDIUM, after.title().isEmpty() ? "Title lost" : "Title changed", url, "The page title is different.",
                beforeAfter(before.title(), after.title()));
        if (!same(before.heading(), after.heading()))
            add(LOW, after.heading().isEmpty() ? "Heading lost" : "Heading changed", url, "The main heading is different.",
                beforeAfter(before.heading(), after.heading()));
        if (!before.description().isEmpty() && after.description().isEmpty())
            add(LOW, "Description lost", url, "The description shown in search results is gone.", List.of("Before: " + before.description()));
        if (after.forms() < before.forms())
            add(HIGH, "Form lost", url, "The old page has " + before.forms() + " form(s) and the new one has " + after.forms() + ".", List.of());

        String newText = plain(after.text());
        List<String> lost = before.blocks().stream()
            .filter(block -> !same(block, before.heading()))      // headings are reported above
            .filter(block -> !newText.contains(plain(block))).toList();
        if (!lost.isEmpty())
            add(lost.size() * 2 > before.blocks().size() ? HIGH : MEDIUM, "Text lost or changed", url,
                lost.size() + " of " + before.blocks().size() + " pieces of text aren't on the new page.", shorten(lost));

        Set<String> newImages = after.images().stream().map(Comparer::fileName).collect(Collectors.toSet());
        List<String> lostImages = before.images().stream().map(Comparer::fileName)
            .filter(name -> !newImages.contains(name)).distinct().toList();
        if (!lostImages.isEmpty())
            add(MEDIUM, "Image lost", url, lostImages.size() + " image(s) aren't on the new page, or were renamed.", shorten(lostImages));
    }

    /** Checks every link and image on the new site once, and lists the pages that use the broken ones. */
    private void checkLinks(Crawler.Crawl site) {
        Map<URI, Set<String>> usedOn = new LinkedHashMap<>();
        Set<URI> images = new LinkedHashSet<>();
        for (Page page : site.pages().values()) {
            for (URI link : page.links()) usedOn.computeIfAbsent(link, x -> new LinkedHashSet<>()).add(page.key());
            for (URI image : page.images()) {
                usedOn.computeIfAbsent(image, x -> new LinkedHashSet<>()).add(page.key());
                images.add(image);
            }
        }
        System.out.println("Checking " + usedOn.size() + " links and images...");
        Map<String, Fetcher.Result> checked = new LinkedHashMap<>(site.answers());
        usedOn.forEach((url, pages) -> {
            boolean ours = site.site().contains(url);
            Fetcher.Result result = checked.computeIfAbsent(ours ? site.site().key(url) : url.toString(), x -> fetcher.check(url));
            if (result.ok()) return;
            String kind = images.contains(url) ? "image" : "link";
            List<String> details = new ArrayList<>(List.of("Answer: " + (result.status() == 0 ? "none" : "status " + result.status())));
            details.addAll(shorten(pages.stream().map(page -> "Used on: " + page).toList()));
            // other sites often turn programs away, or are down for a moment, so those need a look by a person
            boolean certain = ours || result.status() == 404 || result.status() == 410;
            if (certain) add(HIGH, "Broken " + kind, url, "This " + kind + " doesn't work.", details);
            else add(LOW, "Check by hand", url, "Another site didn't let this " + kind + " be checked.", details);
        });
    }

    private void add(Issue.Severity severity, String type, URI page, String summary, List<String> details) {
        issues.add(new Issue(severity, type, page.toString(), summary, details));
    }

    private static List<String> beforeAfter(String before, String after) {
        return List.of("Before: " + (before.isEmpty() ? "(none)" : before), "After: " + (after.isEmpty() ? "(none)" : after));
    }

    private static List<String> shorten(List<String> items) {
        List<String> shown = new ArrayList<>(items.stream().limit(5)
            .map(item -> item.length() > 200 ? item.substring(0, 200) + "..." : item).toList());
        if (items.size() > 5) shown.add("and " + (items.size() - 5) + " more");
        return shown;
    }

    private static boolean same(String a, String b) { return plain(a).equals(plain(b)); }

    // so that curly quotes, capitals and spacing don't count as changes
    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    private static String fileName(URI url) {
        String path = url.getPath();
        return path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
    }
}
