package app.guard.web;

import java.net.URI;

/**
 * Decides what happens when the page wants to go to another address.
 * Takes: the address, whether the whole page moves (not a frame inside it), the host rules.
 * Gives: a Step; for INSIDE and ASK also the cleaned address.
 * Errors: none; an address that cannot be read is refused.
 * Proved by: StepsTest.
 * Not inside: opening anything (MainActivity), cleaning links (Links).
 */
final class Steps {
    enum Kind { STAY, REFUSE, REFUSE_APP, INSIDE, ASK }

    static final class Step {
        final Kind kind;
        final String url;

        Step(Kind kind, String url) { this.kind = kind; this.url = url; }
    }

    private Steps() {}

    static Step next(String url, String scheme, String host, boolean wholePage, HostPolicy policy) {
        if ("https".equals(scheme) && policy.hostAllowed(host) && !Links.isRedirect(host)) return new Step(Kind.STAY, null);
        if (!wholePage) return new Step(Kind.REFUSE, null);
        String target = Links.target(url);
        if (target == null) return new Step(Kind.REFUSE_APP, null);
        if (!HostPolicy.isInstagram(URI.create(target).getHost())) return new Step(Kind.ASK, target);
        return new Step(Kind.INSIDE, target.replaceFirst("^(?i)http:", "https:")); // The gate lets only encrypted pages pass.
    }
}
