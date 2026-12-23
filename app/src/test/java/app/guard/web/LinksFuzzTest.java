package app.guard.web;

import static org.junit.Assert.*;
import java.util.Random;
import org.junit.Test;

public class LinksFuzzTest {
    @Test public void anyTextGivesAWebAddressOrNull() {
        String[] parts = {"https://", "http://", "l.instagram.com", "/?u=", "%", "%3A%2F%2F", "&", "#", "?", "javascript:", "intent://", "a.b", "fbclid=1", "\u0000", "é", " ", "=", "utm_x=2"};
        Random random = new Random(1);
        for (int i = 0; i < 50_000; i++) {
            StringBuilder s = new StringBuilder();
            for (int n = random.nextInt(8); n >= 0; n--) s.append(parts[random.nextInt(parts.length)]);
            String t = Links.target(s.toString());
            assertTrue(s + " -> " + t, t == null || t.startsWith("https://") || t.startsWith("http://"));
            if (t != null) java.net.URI.create(t);
        }
    }
}
