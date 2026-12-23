package app.guard.web;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Writes the text of "Does Not Work": three facts, nothing else.
 * Takes: what does not work (one of a fixed list), the version of this app, the version of Android.
 * Gives: the text the user sees, and the address of a filled-in GitHub page.
 * Errors: none; a strange version text is cut down to letters, digits and dots.
 * Proved by: ReportTest.
 * Not inside: sending. The user's own browser opens the page and the user presses the button there.
 */
final class Report {
    static final String PAGE = "https://github.com/Pfadfinder-Adam/devil-on-a-leash/issues/new";

    /** Only fixed words: there is no place where an account name or a piece of a page could get in. */
    enum What {
        LOGIN("login"), FEED("feed"), VIDEO("video or sound"), COMMENTS("comments"), MESSAGES("messages"), COOKIES("cookie window"), OTHER("something else");

        final String words;

        What(String words) { this.words = words; }
    }

    private Report() {}

    static String title(What what) { return "Does not work: " + what.words; }

    static String body(What what, String version, String android) {
        return "What does not work: " + what.words + "\nDOL version: " + plain(version) + "\nAndroid version: " + plain(android);
    }

    static String address(What what, String version, String android) {
        return PAGE + "?title=" + encode(title(what)) + "&body=" + encode(body(what, version, android));
    }

    private static String plain(String s) {
        String p = s == null ? "" : s.replaceAll("[^A-Za-z0-9.]", "");
        return p.isEmpty() ? "unknown" : p.substring(0, Math.min(p.length(), 20));
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e); // Every phone knows UTF-8.
        }
    }
}
