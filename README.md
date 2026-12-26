# Migration Checker

Compares an old website with its new version and lists what broke in the move. Runs on your own computer.

## Use it

You need JDK 21 or newer.

1. Put the two addresses in `urls.txt`:

   ```
   old=https://www.example.com/
   new=https://new.example.com/
   ```

2. Run it (Windows PowerShell):

   ```powershell
   .\run.bat
   ```

   On Mac or Linux, use `sh run.sh`.

3. Open `report.html`.

To try it without a real site, run `.\run.bat demo`. It starts two small sites on your computer (ports 8081 and 8082), checks them, and says how many of the problems listed in `demo/planted.txt` it found.

Only check sites you own or have permission to test.

## What it finds

- Missing pages, and moved pages whose old address doesn't redirect
- Pages that exist but aren't linked
- Broken links and images
- Lost text, images and forms
- Changed titles and headings, and lost descriptions
- Pages newly hidden from search engines

## How it works

| Step | File |
|---|---|
| Read `urls.txt` | `Settings.java` |
| Visit every page on both sites | `Crawler.java`, `Fetcher.java` |
| Pull out the title, text, links and images | `Page.java` |
| Pair old pages with new ones: same address, then redirect, then similar content | `Matcher.java` |
| Compare each pair and check links | `Comparer.java` |
| Write the report | `Report.java` |

HTML is read with [jsoup](https://jsoup.org) (MIT license), included in `lib`.

## Limits

- It can't see content that a page builds with JavaScript.
- It can't log in, and it doesn't compare how pages look.
- It doesn't read `robots.txt`.
