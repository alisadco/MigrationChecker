package checker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes the results as one web page. */
final class Report {
    private Report() {}

    private static final String STYLE = """
        :root{color-scheme:light dark;--line:light-dark(#d9dde3,#3a4049);--soft:light-dark(#59626f,#a5adb8);--card:light-dark(#fff,#1e2228)}
        body{font:16px/1.5 system-ui,sans-serif;max-width:960px;margin:0 auto;padding:32px 20px;background:light-dark(#f5f6f8,#15181c)}
        h1{margin:0 0 8px;font-size:28px}h2{margin:36px 0 12px;font-size:20px}
        p{margin:4px 0}.soft,small{color:var(--soft)}a{color:light-dark(#0b57b7,#7db4ff)}a,li,td{overflow-wrap:anywhere}
        .issue{background:var(--card);border:1px solid var(--line);border-radius:8px;padding:14px 16px;margin:10px 0}
        .issue h3{margin:0 0 4px;font-size:16px}.issue ul{margin:8px 0 0;padding-left:20px}
        .tag{font-size:12px;font-weight:600;border-radius:4px;padding:2px 7px;margin-right:8px;color:#fff}
        .HIGH{background:#b3261e}.MEDIUM{background:#8a5300}.LOW{background:#4a5563}
        .warn{border:1px solid #8a5300;border-radius:8px;padding:10px 14px;margin:14px 0}
        .scroll{overflow-x:auto}table{border-collapse:collapse;width:100%;background:var(--card)}
        th,td{text-align:left;padding:8px 10px;border:1px solid var(--line);vertical-align:top}
        """;

    static void write(Path file, Crawler.Crawl oldSite, Crawler.Crawl newSite, List<Matcher.Match> matches,
                      List<Issue> issues, List<String> warnings) throws IOException {
        StringBuilder out = new StringBuilder("<!DOCTYPE html><html lang=\"en\"><meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Migration report</title><style>")
            .append(STYLE).append("</style><h1>Migration report</h1>");
        out.append("<p>Old site: ").append(link(oldSite.site().start().toString())).append(" <span class=soft>(")
            .append(oldSite.pages().size()).append(" pages)</span></p><p>New site: ").append(link(newSite.site().start().toString()))
            .append(" <span class=soft>(").append(newSite.pages().size()).append(" pages)</span></p>");
        for (String warning : warnings) out.append("<p class=warn>").append(escape(warning)).append("</p>");

        out.append("<h2>").append(issues.isEmpty() ? "No problems found" : "Problems (" + issues.size() + ")").append("</h2><p>");
        for (Issue.Severity severity : Issue.Severity.values())
            out.append("<span class=\"tag ").append(severity).append("\">").append(name(severity)).append(": ")
                .append(issues.stream().filter(issue -> issue.severity() == severity).count()).append("</span>");
        out.append("</p>");
        for (Issue issue : issues) {
            out.append("<div class=issue><h3><span class=\"tag ").append(issue.severity()).append("\">").append(name(issue.severity()))
                .append("</span>").append(escape(issue.type())).append("</h3><p>").append(link(issue.page())).append("</p><p>")
                .append(escape(issue.summary())).append("</p>");
            if (!issue.details().isEmpty()) {
                out.append("<ul>");
                for (String detail : issue.details()) out.append("<li>").append(escape(detail)).append("</li>");
                out.append("</ul>");
            }
            out.append("</div>");
        }

        out.append("<h2>How the pages were matched</h2><div class=scroll><table><tr><th>Old page<th>New page<th>Matched by</tr>");
        for (Matcher.Match match : matches)
            out.append("<tr><td>").append(escape(match.oldPage().key())).append("<td>")
                .append(match.newPage() == null ? "-" : escape(match.newPage().key())).append("<td>").append(how(match)).append("</tr>");
        out.append("</table></div></html>");
        Files.writeString(file, out);
    }

    private static String how(Matcher.Match match) {
        return switch (match.how()) {
            case SAME_ADDRESS -> "Same address";
            case NOT_LINKED -> "Same address (not linked)";
            case REDIRECT -> "Redirect";
            case SIMILAR -> "Similar content, " + Math.round(match.score() * 100) + "%";
            case MISSING -> "Not found";
        };
    }

    private static String name(Issue.Severity severity) {
        return severity.name().charAt(0) + severity.name().substring(1).toLowerCase();
    }

    private static String link(String url) {
        return "<a href=\"" + escape(url) + "\">" + escape(url) + "</a>";
    }

    // text from the checked sites must never run as part of the report
    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
