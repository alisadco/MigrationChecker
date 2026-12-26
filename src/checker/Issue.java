package checker;

import java.util.List;

/** One problem. page is the address to open; details are the specifics. */
record Issue(Severity severity, String type, String page, String summary, List<String> details) {
    enum Severity { HIGH, MEDIUM, LOW }
}
