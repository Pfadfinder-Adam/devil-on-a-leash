package app.guard.web;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Turns Instagram's tracking redirect into the real address and drops tracking tags.
 * Takes: a link.
 * Gives: the clean web address, or null when it is not a web address.
 * Errors: none; an unreadable link gives null.
 * Proved by: GuardTest, LinksFuzzTest.
 * Not inside: opening the link (MainActivity), where it may open (Steps).
 */
final class Links {
    private Links() {}

    /** The real web address behind a link, or null when it is not a web address. */
    static String target(String url) {
        try {
            for (int i = 0; i < 6; i++) { // A redirect can stand inside a redirect.
                URI u = new URI(url);
                if (!isRedirect(u.getHost())) return strip(url);
                String inner = param(u.getRawQuery(), "u");
                if (inner == null) return null;
                url = URLDecoder.decode(inner, StandardCharsets.UTF_8.name());
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Meta's pages that count a tap on a link before they pass it on. */
    static boolean isRedirect(String host) {
        String h = HostPolicy.clean(host);
        return h.equals("l.instagram.com") || h.equals("l.facebook.com") || h.equals("lm.facebook.com") || h.equals("l.threads.com");
    }

    private static String strip(String url) throws Exception {
        URI u = new URI(url);
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        if (!(scheme.equals("https") || scheme.equals("http")) || u.getHost() == null) return null;
        // "https://www.instagram.com@evil.com/" leads to evil.com: the user must see that.
        if (u.getRawUserInfo() != null) url = url.replaceFirst("//[^/?#]*@", "//");
        String query = u.getRawQuery();
        if (query == null) return url;
        StringBuilder kept = new StringBuilder();
        for (String part : query.split("&")) {
            String name = part.split("=", 2)[0].toLowerCase(Locale.ROOT);
            if (name.equals("fbclid") || name.equals("igshid") || name.equals("igsh") || name.startsWith("utm_")) continue;
            if (kept.length() > 0) kept.append('&');
            kept.append(part);
        }
        int q = url.indexOf('?');
        int f = url.indexOf('#', q);
        return url.substring(0, q) + (kept.length() > 0 ? "?" + kept : "") + (f >= 0 ? url.substring(f) : "");
    }

    private static String param(String query, String name) {
        if (query == null) return null;
        for (String part : query.split("&")) if (part.startsWith(name + "=")) return part.substring(name.length() + 1);
        return null;
    }
}
