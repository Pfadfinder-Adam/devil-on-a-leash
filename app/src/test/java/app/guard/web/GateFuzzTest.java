package app.guard.web;

import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.junit.Test;

public class GateFuzzTest {
    @Test public void rubbishNeverOpensTheGateAndTheGateSurvives() throws Exception {
        String[] parts = {"CONNECT ", "GET ", "www.facebook.com", "localhost", ":443", ":", ":99999999999", " HTTP/1.1", "\r\n", "\r\n\r\n", "\u0000", "[::1", "]", "@www.instagram.com", "/", "%00"};
        Random random = new Random(1);
        try (GuardProxy g = new GuardProxy(new HostPolicy(), h -> { })) {
            for (int i = 0; i < 400; i++) {
                StringBuilder s = new StringBuilder();
                for (int n = random.nextInt(9); n >= 0; n--) s.append(parts[random.nextInt(parts.length)]);
                try (Socket c = new Socket("127.0.0.1", g.port())) {
                    c.setSoTimeout(5000);
                    c.getOutputStream().write((s + "\r\n\r\n").getBytes("ISO-8859-1"));
                    c.shutdownOutput();
                    String answer = new String(c.getInputStream().readAllBytes(), "ISO-8859-1");
                    assertFalse(s.toString(), answer.contains("200"));
                } catch (SocketException e) { /* closed: also a refusal */ }
            }
            try (Socket c = new Socket("127.0.0.1", g.port())) {
                c.getOutputStream().write("CONNECT x.org:443 HTTP/1.1\r\n\r\n".getBytes());
                assertTrue(new BufferedReader(new InputStreamReader(c.getInputStream())).readLine().contains("403"));
            }
        }
    }
}
