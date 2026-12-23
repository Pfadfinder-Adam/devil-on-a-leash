package app.guard.web;

import static org.junit.Assert.*;
import java.net.URI;
import org.junit.Test;

public class StepsTest {
    private static String next(String url, boolean whole) {
        URI u = URI.create(url);
        Steps.Step s = Steps.next(url, u.getScheme(), u.getHost(), whole, new HostPolicy());
        return s.kind + (s.url == null ? "" : " " + s.url);
    }

    @Test public void eachKindOfAddress() {
        assertEquals("STAY", next("https://www.instagram.com/p/1/", true));
        assertEquals("INSIDE https://www.instagram.com/p/1/", next("http://www.instagram.com/p/1/", true));
        assertEquals("ASK https://example.org/", next("https://example.org/?fbclid=1", true));
        assertEquals("ASK https://example.org/", next("https://l.instagram.com/?u=https%3A%2F%2Fexample.org%2F", true));
        assertEquals("REFUSE_APP", next("intent://x#Intent;end", true));
        assertEquals("REFUSE_APP", next("instagram://user", true));
        assertEquals("REFUSE", next("https://example.org/", false));
        assertEquals("REFUSE", next("intent://x#Intent;end", false));
    }
}
