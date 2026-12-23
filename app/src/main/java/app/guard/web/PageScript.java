package app.guard.web;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

/**
 * Builds the script that runs before the page.
 * Takes: the texts of the FILES, the user's words, the usage report paths to stop (empty: none).
 * Gives: one script text.
 * Errors: IllegalStateException when a file lost its placeholder (a mistake in the app, not of the user).
 * Proved by: PageScriptTest.
 * Not inside: what the scripts do (assets/*.js), putting the script into the page (MainActivity).
 */
final class PageScript {
    static final String[] FILES = {"locks.js", "cookies.js", "words.js"};
    private static final String WORDS = "/*WORDS*/[]/*END*/";
    private static final String REPORTS = "/*REPORTS*/[]/*END*/";

    private PageScript() {}

    static String build(List<String> files, List<String> words, List<String> reports) {
        // JSONArray escapes quotes and line ends, so a word can never become code.
        String list = new JSONArray(words).toString().replace("\u2028", " ").replace("\u2029", " ");
        String text = String.join("\n", files);
        if (!text.contains(WORDS) || !text.contains(REPORTS)) throw new IllegalStateException("placeholder missing");
        return text.replace(REPORTS, new JSONArray(reports).toString()).replace(WORDS, list);
    }

    /** One word or phrase per line; empty lines are dropped. */
    static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.split("\n")) if (!w.trim().isEmpty()) out.add(w.trim());
        return out;
    }
}
