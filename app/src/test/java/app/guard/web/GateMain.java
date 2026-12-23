package app.guard.web;

import java.io.IOException;
import java.net.Socket;

/** Starts the gate alone for webtest/gate.test.js. Argument: the test machine's own proxy as ip:port, if it has one. */
public final class GateMain {
    public static void main(String[] a) throws Exception {
        GuardProxy g = new GuardProxy(new HostPolicy(), System.out::println) {
            @Override Socket connect(String host) throws IOException {
                if (a.length == 0) return super.connect(host);
                String[] at = a[0].split(":");
                Socket s = new Socket(at[0], Integer.parseInt(at[1]));
                s.getOutputStream().write(("CONNECT " + host + ":443 HTTP/1.1\r\nHost: " + host + ":443\r\n\r\n").getBytes());
                if (!requestLine(s.getInputStream()).contains(" 200")) { s.close(); throw new IOException("refused"); }
                return s;
            }
        };
        System.out.println("PORT " + g.port());
        while (System.in.read() >= 0) { }
    }
}
