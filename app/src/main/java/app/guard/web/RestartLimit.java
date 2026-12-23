package app.guard.web;

/**
 * Stops a page that keeps breaking from restarting forever and draining the battery.
 * Takes: the time now, in milliseconds since the phone started.
 * Gives: true when the page may load again: at most one restart a minute.
 * Errors: none.
 * Proved by: RestartLimitTest.
 * Not inside: the restart itself (MainActivity).
 */
final class RestartLimit {
    private static final long MINUTE = 60_000;
    private long last = -MINUTE - 1;

    boolean mayRestart(long now) {
        boolean ok = now - last > MINUTE;
        last = now;
        return ok;
    }
}
