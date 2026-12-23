package app.guard.web;

import static org.junit.Assert.*;
import org.junit.Test;

/** Bug found while building 0.1: a page that broke at every start restarted forever. */
public class RestartLimitTest {
    @Test public void onlyOnceAMinute() {
        RestartLimit r = new RestartLimit();
        assertTrue(r.mayRestart(0));
        assertFalse(r.mayRestart(5_000));
        assertFalse(r.mayRestart(60_000));
        assertTrue(r.mayRestart(130_000));
    }
}
