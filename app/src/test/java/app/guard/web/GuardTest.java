package app.guard.web;

import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;

public class GuardTest {
    @Test public void onlyInstagramHosts() {
        HostPolicy p = new HostPolicy();
        for (String h : new String[]{"www.instagram.com", "INSTAGRAM.com.", "static.cdninstagram.com", "scontent-fra5-1.xx.fbcdn.net", "edge-chat.instagram.com"}) assertTrue(h, p.hostAllowed(h));
        for (String h : new String[]{"www.facebook.com", "connect.facebook.net", "graph.instagram.com", "localhost", "127.0.0.1", "[::1]", "evilinstagram.com", "instagram.com.evil.com", "google.com", "", null}) assertFalse("" + h, p.hostAllowed(h));
        for (String h : new String[]{"z-p4.graph.instagram.com", "z-p42.graph.instagram.com", "genai-graph.instagram.com", "payments-graph.instagram.com", "od.instagram.com", "b.i.instagram.com", "maps.instagram.com", "survey.instagram.com", "shortwave.instagram.com", "preprod.instagram.com",
                "meta-ohttp-relay-prod.fastly-edge.com", "graph.facebook.com", "gateway.facebook.com", "meta.ai"}) assertFalse(h, p.hostAllowed(h));
        // Needed for login, live messages, pictures and help.
        for (String h : new String[]{"i.instagram.com", "gateway.instagram.com", "graphql.instagram.com", "rupload.instagram.com", "help.instagram.com", "l.instagram.com", "accountscenter.instagram.com"}) assertTrue(h, p.hostAllowed(h));
        p.allowForSession("www.facebook.com");
        assertTrue(p.hostAllowed("www.facebook.com"));
        assertFalse(p.hostAllowed("facebook.com"));
    }

    @Test public void reportsOnly() {
        assertTrue(HostPolicy.isReport("/ajax/bz"));
        assertTrue(HostPolicy.isReport("/logging_client_events"));
        assertFalse(HostPolicy.isReport("/ajax/bzzz"));
        for (String ok : new String[]{"/api/graphql", "/graphql/query", "/ajax/bulk-route-definitions/", "/direct/inbox/", null}) assertFalse(HostPolicy.isReport(ok));
    }

    @Test public void linksAreCleaned() {
        assertEquals("https://example.org/a?x=1#top", Links.target("https://l.instagram.com/?u=https%3A%2F%2Fexample.org%2Fa%3Fx%3D1%26fbclid%3Dabc%23top&e=zzz"));
        assertEquals("https://example.org/", Links.target("https://example.org/?utm_source=ig&igsh=1"));
        for (String bad : new String[]{"intent://x#Intent;end", "instagram://user", "market://details?id=x", "javascript:alert(1)", "file:///sdcard/x", "https://l.instagram.com/?u=intent%3A%2F%2Fx", "https://l.instagram.com/"}) assertNull(bad, Links.target(bad));
    }

    private static String ask(int port, String request) throws IOException {
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(5000);
            s.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream()));
            return r.readLine();
        }
    }

    @Test public void gateRefusesEverythingElse() throws Exception {
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        try (GuardProxy g = new GuardProxy(new HostPolicy(), log::add)) {
            for (String r : new String[]{"CONNECT www.facebook.com:443", "CONNECT localhost:12387", "CONNECT 127.0.0.1:443", "CONNECT [::1]:443", "CONNECT www.instagram.com:80", "GET http://www.instagram.com/", "CONNECT :443"})
                assertTrue(r, ask(g.port(), r + " HTTP/1.1\r\nHost: x\r\n\r\n").contains("403"));
            assertTrue(log.contains("www.facebook.com"));
            assertTrue(log.contains("localhost"));
            for (String a : new String[]{"127.0.0.1", "192.168.178.1", "10.0.0.1", "169.254.1.1", "::1", "fd00::1", "fe80::1", "0.0.0.0"}) assertFalse(a, g.reachable(InetAddress.getByName(a)));
            assertTrue(g.reachable(InetAddress.getByName("157.240.0.174")));
        }
    }

    @Test public void tunnelCarriesBytesAndIsCutOnPause() throws Exception {
        try (ServerSocket echo = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))) {
            Thread t = new Thread(() -> { try { while (true) { Socket s = echo.accept(); new Thread(() -> { try { s.getInputStream().transferTo(s.getOutputStream()); s.shutdownOutput(); } catch (IOException e) { } }).start(); } } catch (IOException e) { } });
            t.setDaemon(true); t.start();
            HostPolicy p = new HostPolicy();
            p.allowForSession("localhost");
            try (GuardProxy g = new GuardProxy(p, h -> { }, echo.getLocalPort()) { @Override boolean reachable(InetAddress a) { return true; } };
                 Socket s = new Socket("127.0.0.1", g.port())) {
                s.setSoTimeout(5000);
                String to = "CONNECT localhost:" + echo.getLocalPort() + " HTTP/1.1\r\n\r\n";
                s.getOutputStream().write(to.getBytes());
                assertEquals("HTTP/1.1 200 OK\r\n\r\n", new String(s.getInputStream().readNBytes(19)));
                byte[] big = new byte[300000];
                new Random(1).nextBytes(big);
                new Thread(() -> { try { s.getOutputStream().write(big); } catch (IOException e) { } }).start();
                assertArrayEquals(big, s.getInputStream().readNBytes(big.length));
                g.setPaused(true);
                int end;
                try { end = s.getInputStream().read(); } catch (IOException e) { end = -1; }
                assertEquals(-1, end);
                assertTrue(ask(g.port(), to).contains("403"));
                g.setPaused(false);
                assertTrue(ask(g.port(), to).contains("200"));
            }
        }
    }
}
