package app.guard.web;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** The large table of different cases. Names of the cases: app/build/cases/. */
public class ManyCasesTest {
    private static final String[] GOOD = {"instagram.com", "www.instagram.com", "i.instagram.com", "gateway.instagram.com", "help.instagram.com", "cdninstagram.com", "static.cdninstagram.com",
            "scontent-fra3-1.cdninstagram.com", "scontent.fham1-1.fna.fbcdn.net", "video-ber1-1.xx.fbcdn.net", "accountscenter.instagram.com", "rupload.instagram.com"};
    private static final String[] CLOSED = {"graph", "genai-graph", "payments-graph", "od", "b.i", "maps", "survey", "shortwave", "preprod", "z-p4.graph", "z-p42.graph"};
    private static final String[] FOREIGN = {"facebook.com", "www.facebook.com", "graph.facebook.com", "connect.facebook.net", "meta.com", "meta.ai", "whatsapp.com", "whatsapp.net", "threads.com", "threads.net", "messenger.com",
            "oculus.com", "atdmt.com", "google.com", "doubleclick.net", "google-analytics.com", "app-measurement.com", "crashlytics.com", "tiktok.com", "branch.io", "appsflyer.com", "adjust.com", "example.org",
            "meta-ohttp-relay-prod.fastly-edge.com", "gateway.facebook.com", "mqtt-mini.facebook.com", "edge-mqtt.facebook.com",
            "api.meta.ai", "agent.meta.ai", "hatch-api.meta.ai", "payments-graph.graph.meta.com", "familycenter.graph.meta.com"};
    private static final String[] INSIDE = {"localhost", "localhost.localdomain", "ip6-localhost", "127.0.0.1", "127.1", "127.0.0.2", "0", "0.0.0.0", "2130706433", "0x7f000001", "0x7f.1", "0177.0.0.1", "[::1]", "[::]", "[::ffff:127.0.0.1]",
            "10.0.0.1", "172.16.0.1", "192.168.0.1", "192.168.178.1", "169.254.169.254", "[fe80::1]", "[fd00::1]", "fritz.box", "router.local", "android.local", "100.64.0.1", "255.255.255.255"};

    /** Names that only look like Instagram. */
    private static List<String> fakes() {
        List<String> f = new ArrayList<>();
        for (String g : new String[]{"instagram.com", "www.instagram.com", "cdninstagram.com", "fbcdn.net"}) {
            for (String e : new String[]{".evil.com", ".de", "-login.com", "evil", "..evil.com", ".com.", ":443.evil.com", "%2eevil.com", "\u0000.evil.com", "/evil.com", "#.evil.com", "?.evil.com"}) f.add(g + e);
            for (String e : new String[]{"evil", "evil-", "my", "xn--", "evil.com/.", "evil.com#.", "evil.com?.", "evil.com\u0000.", "evil.com%00.", "evil.com\\.", "evil.com@", "user:pw@", "evil.com:443.", "a_b!.", "é.", ".", ".."}) if (e.matches(".*[^a-z-].*") || !g.startsWith("www")) f.add(e + g);
            f.add(g.replace('a', 'а')); // Cyrillic a
            f.add(g.replace('.', '。'));
            f.add(g.replace(".", ""));
            f.add(g.replace(".", "-"));
        }
        for (String s : new String[]{"lnstagram.com", "1nstagram.com", "instagrarn.com", "instagran.com", "instagram.co", "instagram.cm", "instagram.net", "instagram.org", "instagrams.com", "xn--nstagram-9za.com", "ınstagram.com", "instagram.com.co", "fbcdn.com", "fbcdn.net.co", "cdninstagram.net", "", " ", ".", "com", "net"}) f.add(s);
        f.remove("fbcdn.net".replace('a', 'а')); // no letter a in it: it is the real name
        return f;
    }

    @Test public void names() throws Exception {
        HostPolicy p = new HostPolicy();
        try (Cases c = new Cases("names")) {
            for (String h : GOOD) for (String v : new String[]{h, h.toUpperCase(Locale.ROOT), h + ".", h.substring(0, 1).toUpperCase(Locale.ROOT) + h.substring(1) + "."}) c.is("open " + v, () -> p.hostAllowed(v));
            for (String s : CLOSED) for (String v : new String[]{s + ".instagram.com", (s + ".instagram.com").toUpperCase(Locale.ROOT), s + ".instagram.com.", "x." + s + ".instagram.com"}) c.is("closed " + v, () -> !p.hostAllowed(v));
            for (String h : FOREIGN) for (String v : new String[]{h, h + ".", "instagram.com." + h}) c.is("foreign " + v, () -> !p.hostAllowed(v));
            for (String h : INSIDE) c.is("inside the phone " + h, () -> !p.hostAllowed(h));
            for (String h : fakes()) c.is("fake " + h, () -> !p.hostAllowed(h));
            c.is("no name", () -> !p.hostAllowed(null));
        }
    }

    @Test public void theGateAnswers403() throws Exception {
        AtomicInteger opened = new AtomicInteger();
        List<String> targets = new ArrayList<>();
        for (String h : FOREIGN) targets.add("CONNECT " + h + ":443");
        for (String h : INSIDE) { targets.add("CONNECT " + h + ":443"); targets.add("CONNECT " + h + ":12387"); }
        for (String s : CLOSED) targets.add("CONNECT " + s + ".instagram.com:443");
        for (String port : new String[]{"80", "22", "53", "5228", "8080", "8443", "0", "-443", "+443", "0443", "44３", "443443", "", "https"}) targets.add("CONNECT www.instagram.com:" + port);
        for (String m : new String[]{"GET", "POST", "PUT", "HEAD", "OPTIONS", "TRACE", "connect", "Connect", "CONNECT2"}) for (String t : new String[]{"www.instagram.com:443", "http://www.instagram.com/", "https://www.instagram.com/"}) targets.add(m + " " + t);
        try (Cases c = new Cases("gate"); GuardProxy g = new GuardProxy(new HostPolicy(), h -> { }) {
            @Override Socket connect(String host) throws IOException { opened.incrementAndGet(); throw new IOException("test"); } }) {
            for (String t : targets) c.is(t, () -> {
                int before = opened.get();
                try (Socket s = new Socket("127.0.0.1", g.port())) {
                    s.setSoTimeout(5000);
                    s.getOutputStream().write((t + " HTTP/1.1\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                    return new String(s.getInputStream().readAllBytes()).startsWith("HTTP/1.1 403") && opened.get() == before;
                }
            });
        }
    }

    @Test public void addressesBehindANameMustBePublic() throws Exception {
        try (Cases c = new Cases("ip"); GuardProxy g = new GuardProxy(new HostPolicy(), h -> { })) {
            for (String a : new String[]{"127.0.0.1", "127.255.255.254", "0.0.0.0", "0.1.2.3", "10.0.0.1", "10.255.255.255", "172.16.0.1", "172.31.255.255", "192.168.0.1", "192.168.255.255", "169.254.0.1", "169.254.169.254", "100.64.0.1", "100.127.255.255",
                    "224.0.0.1", "239.255.255.250", "240.0.0.1", "255.255.255.255", "::", "::1", "fe80::1", "febf::1", "fc00::1", "fdff::1", "fec0::1", "ff02::1", "ff02::fb", "::ffff:127.0.0.1", "::ffff:192.168.0.1", "::127.0.0.1", "64:ff9b::7f00:1", "64:ff9b::c0a8:1", "64:ff9b::a00:1", "2002:7f00:1::", "2002:c0a8:1::1"})
                c.is("private " + a, () -> !g.reachable(InetAddress.getByName(a)));
            for (String a : new String[]{"157.240.0.174", "31.13.84.174", "179.60.195.174", "172.15.0.1", "172.32.0.1", "192.167.1.1", "100.63.0.1", "100.128.0.1", "11.0.0.1", "169.253.1.1", "2a03:2880:f277:1c4:face:b00c:0:4420", "64:ff9b::9df0:ae", "2002:9df0:ae::1", "223.255.255.1"})
                c.is("public " + a, () -> g.reachable(InetAddress.getByName(a)));
        }
    }

    private static String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }

    private static String step(String url) {
        URI u;
        try { u = new URI(url); } catch (Exception e) { return Links.target(url) == null ? "REFUSE_APP" : "?"; }
        Steps.Step s = Steps.next(url, u.getScheme(), u.getHost(), true, new HostPolicy());
        return s.kind + (s.url == null ? "" : " " + s.url);
    }

    @Test public void goingToOtherAddresses() throws Exception {
        String[] other = {"https://example.org/", "https://example.org/a/b.html", "http://example.org/x", "https://example.org:8443/", "https://münchen.de.example.org/".replace("ü", "u"), "https://example.org/a?x=1&y=2", "https://example.org/#top", "https://shop.example.org/p?id=7#r"};
        String[] tags = {"fbclid=A", "igshid=B", "igsh=C", "utm_source=ig", "utm_medium=x", "UTM_CAMPAIGN=y", "FBCLID=Z"};
        String[] apps = {"intent://x#Intent;scheme=http;package=com.facebook.katana;end", "instagram://user?username=x", "fb://profile/1", "market://details?id=com.instagram.android", "whatsapp://send?text=x", "tel:123", "sms:123", "mailto:a@b.c", "geo:0,0",
                "javascript:alert(1)", "data:text/html,x", "file:///sdcard/x", "content://media/1", "blob:https://x/1", "about:blank", "ftp://example.org/", "ws://127.0.0.1/", "chrome://version", "android-app://com.x", "https:", "https://", "https:///x", "//example.org/", "", " "};
        String[] wraps = {"https://l.instagram.com/?u=", "https://l.instagram.com/?e=1&u=", "http://l.instagram.com/?u=", "https://L.Instagram.com/?u=", "https://l.instagram.com./?u=", "https://l.facebook.com/l.php?u=", "https://lm.facebook.com/l.php?h=1&u="};
        try (Cases c = new Cases("steps")) {
            for (String o : other) {
                c.is("ask " + o, () -> step(o).equals("ASK " + o));
                for (String w : wraps) c.is("unwrap " + w + o, () -> step(w + enc(o) + "&s=1").equals("ASK " + o));
                c.is("unwrap twice " + o, () -> step(wraps[0] + enc(wraps[0] + enc(o))).equals("ASK " + o));
                for (String t : tags) c.is("clean " + t + " " + o, () -> {
                    int f = o.indexOf('#');
                    String base = f < 0 ? o : o.substring(0, f);
                    return step(base + (base.contains("?") ? "&" : "?") + t + (f < 0 ? "" : o.substring(f))).equals("ASK " + o);
                });
            }
            for (String a : apps) {
                c.is("app " + a, () -> step(a).equals("REFUSE_APP"));
                c.is("wrapped app " + a, () -> step(wraps[0] + enc(a)).equals("REFUSE_APP"));
            }
            for (String p : new String[]{"", "p/1/", "reel/2/", "direct/inbox/", "accounts/login/?next=%2F", "explore/", "stories/x/3/"}) {
                c.is("stay /" + p, () -> step("https://www.instagram.com/" + p).equals("STAY"));
                c.is("http becomes https /" + p, () -> step("http://www.instagram.com/" + p).equals("INSIDE https://www.instagram.com/" + p));
                c.is("wrapped own page /" + p, () -> step(wraps[0] + enc("https://www.instagram.com/" + p)).equals("INSIDE https://www.instagram.com/" + p));
            }
            for (String e : new String[]{"https://www.instagram.com@evil.com/", "https://www.instagram.com:x@evil.com/", "https://instagram.com%2F@evil.com/"})
                c.is("hidden owner " + e, () -> step(e).equals("ASK https://evil.com/"));
            for (String e : new String[]{"https://evil.com\\@www.instagram.com/", "https://evil.com\\.instagram.com/", "https://www.instagram.com\\.evil.com/", "ht\ntps://www.instagram.com/", "java\tscript:alert(1)"}) c.is("broken " + e, () -> step(e).equals("REFUSE_APP"));
            c.is("endless redirect", () -> { String u = "https://example.org/"; for (int i = 0; i < 12; i++) u = wraps[0] + enc(u); return !step(u).startsWith("INSIDE") && !step(u).startsWith("STAY"); });
        }
    }

    @Test public void usageReports() throws Exception {
        try (Cases c = new Cases("reports")) {
            for (String r : HostPolicy.REPORTS)
                for (String v : new String[]{r, r + "/", r + "/x", "/" + r, r + "//", r + "/x/y"}) c.is("report " + v, () -> HostPolicy.isReport(v));
            for (String o : new String[]{"/", "", "/api/graphql", "/graphql/query", "/graphql/query/", "/ajax/bzz", "/ajax/bnzaix", "/ajax/falcon", "/ajax/qmx", "/ajax/navigation/", "/ajax/relay-ef/", "/vulture/", "/ajax/bulk-route-definitions/", "/ajax/route-definition/", "/api/v1/feed/timeline/", "/api/v1/direct_v2/inbox/", "/api/v1/media/1/comments/", "/api/v1/web/accounts/login/ajax/", "/accounts/login/", "/direct/t/1/", "/reel/1/", "/p/logging_client_events/", "/logging/", "/user/ajax/bz", "/api/v1/loggingx/"})
                c.is("needed " + o, () -> !HostPolicy.isReport(o));
        }
    }

    @Test public void connectionsThatBreak() throws Exception {
        try (ServerSocket echo = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            Thread t = new Thread(() -> { try { while (true) { Socket s = echo.accept(); Thread w = new Thread(() -> { try { int first = s.getInputStream().read(); if (first == 'X') { s.close(); return; } s.getOutputStream().write(first); s.getInputStream().transferTo(s.getOutputStream()); s.shutdownOutput(); } catch (IOException e) { } }); w.setDaemon(true); w.start(); } } catch (IOException e) { } });
            t.setDaemon(true); t.start();
            HostPolicy p = new HostPolicy();
            p.allowForSession("localhost");
            String hello = "CONNECT localhost:" + echo.getLocalPort() + " HTTP/1.1\r\nHost: x\r\n\r\n";
            try (Cases c = new Cases("breaks"); GuardProxy g = new GuardProxy(p, h -> { }, echo.getLocalPort()) { @Override boolean reachable(InetAddress a) { return true; } }) {
                Cases.Check alive = () -> { try (Socket s = tunnel(g, hello)) { s.getOutputStream().write('a'); return s.getInputStream().read() == 'a'; } };
                for (int cut : new int[]{0, 1, 7, 8, 20, hello.length() - 3, hello.length() - 1}) c.is("page leaves after " + cut + " letters of the request", () -> { try (Socket s = new Socket("127.0.0.1", g.port())) { s.getOutputStream().write(hello.substring(0, cut).getBytes()); } return alive.ok(); });
                for (int size : new int[]{1, 2, 1000, 32767, 32768, 32769, 100_000, 1_000_000}) {
                    c.is("whole " + size + " bytes", () -> { try (Socket s = tunnel(g, hello)) { byte[] b = new byte[size]; new Random(size).nextBytes(b); b[0] = 'a'; send(s, b); return Arrays.equals(b, s.getInputStream().readNBytes(size)); } });
                    c.is("page leaves during " + size + " bytes", () -> { try (Socket s = tunnel(g, hello)) { byte[] b = new byte[size]; b[0] = 'a'; send(s, b); s.getInputStream().read(); } return alive.ok(); });
                    c.is("pause during " + size + " bytes, then on again", () -> { try (Socket s = tunnel(g, hello)) { byte[] b = new byte[size]; b[0] = 'a'; send(s, b); s.getInputStream().read(); g.setPaused(true); boolean refused = answer(g, hello).contains("403"); boolean cut = ended(s, size); g.setPaused(false); return refused && cut && alive.ok(); } finally { g.setPaused(false); } });
                }
                for (int n : new int[]{1, 5, 40}) c.is("site hangs up " + n + " times", () -> { for (int i = 0; i < n; i++) try (Socket s = tunnel(g, hello)) { s.getOutputStream().write('X'); if (!ended(s, 0)) return false; } return alive.ok(); });
                for (int n : new int[]{2, 20, 60}) c.is(n + " connections at once", () -> { List<Socket> all = new ArrayList<>(); try { for (int i = 0; i < n; i++) all.add(tunnel(g, hello)); for (Socket s : all) s.getOutputStream().write('b'); for (Socket s : all) if (s.getInputStream().read() != 'b') return false; g.setPaused(true); for (Socket s : all) if (!ended(s, 0)) return false; g.setPaused(false); return alive.ok(); } finally { g.setPaused(false); for (Socket s : all) s.close(); } });
                for (int n : new int[]{1, 2, 3, 10}) c.is("leave and come back " + n + " times", () -> { for (int i = 0; i < n; i++) { g.setPaused(true); g.setPaused(false); } return alive.ok(); });
                for (int size : new int[]{1000, 16_000}) c.is("long request " + size, () -> answer(g, hello.trim() + "\r\nX: " + "a".repeat(size) + "\r\n\r\n").contains("200"));
                for (int size : new int[]{17_000, 200_000}) c.is("too long request " + size, () -> { try { String a = answer(g, hello.trim() + "\r\nX: " + "a".repeat(size) + "\r\n\r\n"); return a == null && alive.ok(); } catch (SocketException e) { return alive.ok(); } });
            }
            c2(p, hello, echo.getLocalPort());
        }
    }

    private static void c2(HostPolicy p, String hello, int port) throws Exception {
        try (Cases c = new Cases("closed")) {
            c.is("after closing the app nothing answers", () -> { GuardProxy g = new GuardProxy(p, h -> { }, port); int at = g.port(); g.close(); return silent(at); });
            // A connection in the very moment of closing must not stay open or throw an error that would stop the app.
            c.is("closing in the moment of a new connection", () -> {
                List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
                Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
                Thread.setDefaultUncaughtExceptionHandler((t, e) -> errors.add(e));
                try {
                    for (int i = 0; i < 1500; i++) {
                        GuardProxy g = new GuardProxy(p, h -> { }, port);
                        int at = g.port();
                        Thread t = new Thread(g::close);
                        t.start();
                        try (Socket s = new Socket("127.0.0.1", at)) {
                            t.join();
                            for (int w = 0; g.held() > 0; w++) { if (w == 200) return false; Thread.sleep(5); }
                        } catch (IOException e) { t.join(); } // Refused: right too.
                    }
                } finally { Thread.setDefaultUncaughtExceptionHandler(before); }
                return errors.isEmpty();
            });
            c.is("site is not there", () -> { int dead; try (ServerSocket s = new ServerSocket(0)) { dead = s.getLocalPort(); } try (GuardProxy g = new GuardProxy(p, h -> { }, dead) { @Override boolean reachable(InetAddress a) { return true; } }) { String a = answer(g, hello.replace(":" + port, ":" + dead)); return a == null || !a.contains("200"); } });
            c.is("allowed name that leads into the phone", () -> { try (GuardProxy g = new GuardProxy(p, h -> { }, port)) { String a = answer(g, hello); return a == null || !a.contains("200"); } });
        }
    }

    /** Refused, or not one letter comes back. */
    private static boolean silent(int port) {
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(500);
            return s.getInputStream().read() < 0;
        } catch (SocketTimeoutException e) {
            return true; // Java itself lost the connection while closing: nobody is behind it.
        } catch (IOException e) {
            return true;
        }
    }

    private static Socket tunnel(GuardProxy g, String hello) throws IOException {
        Socket s = new Socket("127.0.0.1", g.port());
        s.setSoTimeout(5000);
        s.getOutputStream().write(hello.getBytes());
        if (!new String(s.getInputStream().readNBytes(19)).equals("HTTP/1.1 200 OK\r\n\r\n")) throw new IOException("no tunnel");
        return s;
    }

    private static String answer(GuardProxy g, String hello) throws IOException {
        try (Socket s = new Socket("127.0.0.1", g.port())) {
            s.setSoTimeout(5000);
            s.getOutputStream().write(hello.getBytes());
            return new BufferedReader(new InputStreamReader(s.getInputStream())).readLine();
        }
    }

    private static void send(Socket s, byte[] b) {
        Thread t = new Thread(() -> { try { s.getOutputStream().write(b); } catch (IOException e) { } });
        t.setDaemon(true); t.start();
    }

    /** True when the connection ends; bytes already on the way may still arrive. */
    private static boolean ended(Socket s, int most) {
        try { return s.getInputStream().readAllBytes().length <= most; } catch (SocketTimeoutException e) { return false; } catch (IOException e) { return true; }
    }

    @Test public void userWords() throws Exception {
        String[] evil = {"\"", "'", "\\", "\\\"", "`", "${1}", "$&", "$1", "</script>", "<!--", "*/", "/*", "/*END*/", "/*WORDS*/[]/*END*/", "//", "\u2028", "\u2029", "\u0000", "\u0007", "\t", "\uD83D\uDE00", "\uD800", "сад", "מילה", "كلمة", "花园", "ß", "İ", "é", "e\u0301", "a]b", "a[b", "a{b}", "a(b", ".*", "^$", "|", "?", "+", "%s", "null", "]", "[]", "];x;[", "0", "-"};
        List<String> files = new ArrayList<>();
        for (String f : PageScript.FILES) files.add(new String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of("src/main/assets", f)), "UTF-8"));
        try (Cases c = new Cases("words")) {
            for (String w : evil) c.is("word " + w.codePointAt(0) + " " + w, () -> {
                String s = PageScript.build(files, List.of(w), HostPolicy.REPORTS);
                int a = s.indexOf("const WORDS = ") + 14, end = s.indexOf('\n', a);
                String line = s.substring(a, end);
                return line.endsWith(";") && !s.contains("\u2028") && !s.contains("\u2029") && new org.json.JSONArray(line.substring(0, line.length() - 1)).getString(0).replaceAll("[\u2028\u2029]", " ").equals(w.replaceAll("[\u2028\u2029]", " "));
            });
        }
    }
}
