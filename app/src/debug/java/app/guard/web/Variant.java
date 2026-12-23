package app.guard.web;

import android.app.Activity;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Test builds only: --es page <url> opens another page, --es upstream <ip:port> goes through the test machine's proxy. */
final class Variant {
    private Variant() {}
    static String startPage(Activity a, String home) {
        String page = a.getIntent().getStringExtra("page");
        return page == null ? home : page;
    }
    static GuardProxy proxy(Activity a, HostPolicy p, GuardProxy.Log log) throws IOException {
        String up = a.getIntent().getStringExtra("upstream");
        if (up == null) return new GuardProxy(p, log);
        String[] at = up.split(":");
        return new GuardProxy(p, log) {
            @Override Socket connect(String host) throws IOException {
                Socket s = new Socket();
                s.connect(new InetSocketAddress(at[0], Integer.parseInt(at[1])), 8000);
                s.getOutputStream().write(("CONNECT " + host + ":443 HTTP/1.1\r\nHost: " + host + ":443\r\n\r\n").getBytes());
                if (!requestLine(s.getInputStream()).contains(" 200")) { s.close(); throw new IOException("refused"); }
                return s;
            }
        };
    }
}
