package checker;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** run: checks the sites in urls.txt. run demo: checks the two demo sites and counts the planted problems it finds. */
public class Main {

    public static void main(String[] args) throws Exception {
        try {
            if (args.length > 0 && args[0].equals("demo")) demo();
            else check(Settings.read(Path.of(args.length > 0 ? args[0] : "urls.txt")));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("\n" + e.getMessage());
            System.exit(1);
        }
    }

    private static List<Issue> check(Settings settings) throws IOException {
        Fetcher fetcher = new Fetcher(settings.delayMs());
        Crawler crawler = new Crawler(fetcher, settings.maxPages());
        System.out.println("Old site: " + settings.oldSite());
        Crawler.Crawl oldSite = crawler.crawl(settings.oldSite());
        System.out.println("New site: " + settings.newSite());
        Crawler.Crawl newSite = crawler.crawl(settings.newSite());

        System.out.println("Matching pages...");
        List<Matcher.Match> matches = new Matcher(fetcher).match(oldSite, newSite);
        List<Issue> issues = new Comparer(fetcher).compare(matches, newSite);

        Path report = Path.of("report.html");
        Report.write(report, oldSite, newSite, matches, issues, warnings(oldSite, newSite));
        System.out.println("\nFound " + issues.size() + " problem(s). Open " + report.toAbsolutePath());
        return issues;
    }

    private static List<String> warnings(Crawler.Crawl... crawls) {
        List<String> warnings = new ArrayList<>();
        for (Crawler.Crawl crawl : crawls) {
            URI start = crawl.site().start();
            if (crawl.reachedLimit())
                warnings.add(start + " has more pages than the limit, so this report is incomplete. Raise max-pages in urls.txt.");
            if (crawl.pages().values().stream().anyMatch(Page::needsJavaScript))
                warnings.add(start + " seems to build some pages with JavaScript, which this tool can't see yet.");
        }
        return warnings;
    }

    private static void demo() throws IOException {
        List<Issue> issues;
        try (DemoSites sites = new DemoSites(Path.of("demo"))) {
            issues = check(new Settings(URI.create("http://localhost:8081/"), URI.create("http://localhost:8082/"), 50, 0));
        }
        // demo/planted.txt lists what we broke on purpose, as: type | end of the address
        List<String> planted = Files.readAllLines(Path.of("demo/planted.txt")).stream()
            .filter(line -> line.contains("|")).toList();
        List<Issue> extra = new ArrayList<>(issues);
        int found = 0;
        for (String line : planted) {
            String[] parts = line.split("\\|");
            boolean hit = extra.removeIf(i -> i.type().equals(parts[0].strip()) && i.page().endsWith(parts[1].strip()));
            if (hit) found++;
            else System.out.println("Missed: " + line);
        }
        System.out.println("Demo: found " + found + " of " + planted.size() + " planted problems, with " + extra.size() + " false alarm(s).");
        extra.forEach(issue -> System.out.println("False alarm: " + issue.type() + " " + issue.page()));
        if (found < planted.size() || !extra.isEmpty()) System.exit(1);
    }
}
