package app.guard.web;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * The gate. The page has no other way to the internet: every connection asks here first.
 * It opens encrypted tunnels to allowed hosts only and cannot read what is inside them.
 * Takes: the host rules and a listener for refused hosts.
 * Gives: a port on this phone; setPaused(true) cuts every connection.
 * Errors: IOException when no port can be opened; a refused request gets 403, a failed one is closed.
 * Proved by: GuardTest, GateFuzzTest, webtest/gate.test.js.
 * Not inside: which hosts are allowed (HostPolicy).
 */
class GuardProxy implements Closeable {
    interface Log { void blocked(String host); }

    private static final int MAX_HEADER = 16 * 1024;

    private final HostPolicy policy;
    private final Log log;
    private final int targetPort;
    private final ServerSocket server;
    private final ExecutorService threads = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "guard-proxy");
        t.setDaemon(true);
        return t;
    });
    private final Set<Socket> open = ConcurrentHashMap.newKeySet();
    private volatile boolean paused;

    GuardProxy(HostPolicy policy, Log log) throws IOException { this(policy, log, 443); }

    GuardProxy(HostPolicy policy, Log log, int targetPort) throws IOException {
        this.policy = policy;
        this.log = log;
        this.targetPort = targetPort;
        server = new ServerSocket(0, 128, InetAddress.getByName("127.0.0.1"));
        threads.execute(this::accept);
    }

    int port() { return server.getLocalPort(); }

    /** How many connections the gate still holds. */
    int held() { return open.size(); }

    /** While paused every tunnel is cut and no new one opens. */
    void setPaused(boolean value) {
        paused = value;
        if (value) for (Socket s : open) quiet(s);
    }

    private void accept() {
        while (!server.isClosed()) {
            try {
                Socket s = server.accept();
                open.add(s);
                if (server.isClosed()) { drop(s); return; }
                try {
                    threads.execute(() -> serve(s));
                } catch (RejectedExecutionException e) { // Closed in the same moment.
                    drop(s);
                    return;
                }
            } catch (IOException e) {
                if (server.isClosed()) return;
            }
        }
    }

    private void serve(Socket client) {
        Socket remote = null;
        try {
            client.setSoTimeout(15000);
            String line = requestLine(client.getInputStream());
            String[] parts = line.split(" ");
            int colon = parts.length > 1 ? parts[1].lastIndexOf(':') : -1;
            String host = colon > 0 ? parts[1].substring(0, colon) : parts.length > 1 ? parts[1] : "?";
            boolean tunnel = parts.length > 1 && parts[0].equals("CONNECT") && colon > 0
                    && parts[1].substring(colon + 1).equals(Integer.toString(targetPort));
            if (!tunnel || !policy.hostAllowed(host)) {
                if (!paused) log.blocked(HostPolicy.clean(host));
                refuse(client);
                return;
            }
            if (paused) { refuse(client); return; }
            remote = connect(host);
            open.add(remote);
            if (paused) { refuse(client); return; }
            client.setSoTimeout(0);
            client.getOutputStream().write("HTTP/1.1 200 OK\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            Socket out = remote;
            threads.execute(() -> pump(client, out));
            pump(out, client);
        } catch (IOException | RuntimeException e) {
            // A broken connection is normal; the page asks again.
        } finally {
            drop(client);
            drop(remote);
        }
    }

    Socket connect(String host) throws IOException {
        IOException last = new IOException("no address");
        for (InetAddress a : InetAddress.getAllByName(host)) {
            if (!reachable(a)) continue;
            Socket s = new Socket();
            open.add(s);
            try {
                s.connect(new InetSocketAddress(a, targetPort), 8000);
                s.setTcpNoDelay(true);
                return s;
            } catch (IOException e) {
                drop(s);
                last = e;
            }
        }
        throw last;
    }

    /** An allowed name must not lead into the phone itself or the home network. */
    boolean reachable(InetAddress a) {
        byte[] b = a.getAddress();
        if (b.length == 4) return isPublic(b, 0);
        if (a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isMulticastAddress() || (b[0] & 0xfe) == 0xfc) return false;
        if (starts(b, 0x20, 0x02)) return isPublic(b, 2); // 6to4: the old address stands inside the new one.
        if (starts(b, 0, 0x64, 0xff, 0x9b)) return isPublic(b, 12); // Mobile networks without old addresses (NAT64).
        return !starts(b, 0, 0, 0, 0, 0, 0, 0, 0); // Old forms that carry an IPv4 address.
    }

    /** IPv4 address at this place: not the phone, a home, company or carrier network, or a group address. */
    private static boolean isPublic(byte[] b, int at) {
        int x = b[at] & 0xff;
        int y = b[at + 1] & 0xff;
        return !(x == 0 || x == 10 || x == 127 || x >= 224 || (x == 100 && y >= 64 && y < 128) || (x == 169 && y == 254)
                || (x == 172 && y >= 16 && y < 32) || (x == 192 && y == 168));
    }

    private static boolean starts(byte[] b, int... with) {
        for (int i = 0; i < with.length; i++) if ((b[i] & 0xff) != with[i]) return false;
        return true;
    }

    static String requestLine(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int end = 0;
        while (end < 4) {
            int c = in.read();
            if (c < 0 || head.size() > MAX_HEADER) throw new IOException("bad request");
            head.write(c);
            end = c == (end % 2 == 0 ? '\r' : '\n') ? end + 1 : c == '\r' ? 1 : 0;
        }
        String text = new String(head.toByteArray(), StandardCharsets.ISO_8859_1);
        return text.substring(0, text.indexOf('\r'));
    }

    private static void refuse(Socket s) throws IOException {
        s.getOutputStream().write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
    }

    private void pump(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buf = new byte[32 * 1024];
            for (int n; (n = in.read(buf)) >= 0; ) out.write(buf, 0, n);
            to.shutdownOutput();
        } catch (IOException e) {
            quiet(from);
            quiet(to);
        }
    }

    private void drop(Socket s) {
        if (s == null) return;
        quiet(s);
        open.remove(s);
    }

    private static void quiet(Closeable c) {
        try { c.close(); } catch (IOException ignored) { /* already closed */ }
    }

    @Override public void close() {
        quiet(server); // First: whatever was accepted before is in the list, whatever comes later drops itself.
        setPaused(true);
        threads.shutdownNow();
    }
}
