package app.guard.web;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Decides which hosts and paths the page may contact. Everything not listed is closed.
 * Takes: a host or a path.
 * Gives: yes or no.
 * Errors: none; an empty or missing host is closed.
 * Proved by: GuardTest.
 * Not inside: the connections themselves (GuardProxy).
 */
final class HostPolicy {
    private static final String[] ALLOWED = {"instagram.com", "cdninstagram.com", "fbcdn.net"};
    /** Instagram hosts the website should not need: data collection, surveys, AI, payments, test servers. */
    private static final String[] CLOSED = {"graph.instagram.com", "genai-graph.instagram.com", "payments-graph.instagram.com", "od.instagram.com",
            "b.i.instagram.com", "maps.instagram.com", "survey.instagram.com", "shortwave.instagram.com", "preprod.instagram.com"};
    /** Usage reports on hosts that are needed for other things. Time on each post and taps go here too. */
    static final List<String> REPORTS = List.of("/ajax/bz", "/ajax/bnzai", "/ajax/falco", "/ajax/qm", "/ajax/weblite_app_logging", "/ajax/error",
            "/logging/falco", "/logging_client_events", "/api/v1/logging", "/vulture-hits");

    /** Only real host names: a sign like / @ or a zero byte could make the phone look up another name. */
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]+(\\.[a-z0-9_-]+)*");

    private final Set<String> sessionAllowed = ConcurrentHashMap.newKeySet();

    static String clean(String host) {
        if (host == null) return "";
        String h = host.toLowerCase(Locale.ROOT);
        return h.endsWith(".") ? h.substring(0, h.length() - 1) : h;
    }

    void allowForSession(String host) { sessionAllowed.add(clean(host)); }

    boolean hostAllowed(String host) {
        String h = clean(host);
        if (!NAME.matcher(h).matches()) return false;
        if (sessionAllowed.contains(h)) return true;
        for (String c : CLOSED) if (under(h, c)) return false;
        return isInstagram(h);
    }

    static boolean isInstagram(String host) {
        String h = clean(host);
        if (!NAME.matcher(h).matches()) return false;
        for (String a : ALLOWED) if (under(h, a)) return true;
        return false;
    }

    static boolean isReport(String path) {
        if (path == null) return false;
        path = path.replaceAll("/{2,}", "/");
        for (String r : REPORTS) {
            if (path.equals(r) || path.startsWith(r + "/")) return true;
        }
        return false;
    }

    /** Meta's address for sending files. It belongs to Facebook, so it stays closed until the user says yes. */
    static boolean isPhotoUpload(String host) { return clean(host).matches("rupload([.-][a-z0-9.-]+)?\\.facebook\\.com"); }

    private static boolean under(String host, String parent) {
        return host.equals(parent) || host.endsWith("." + parent);
    }
}
