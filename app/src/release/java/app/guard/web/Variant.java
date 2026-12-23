package app.guard.web;

import android.app.Activity;
import java.io.IOException;

/** The installed app: always the feed, always a direct connection. Test builds have their own copy of this class. */
final class Variant {
    private Variant() {}
    static String startPage(Activity a, String home) { return home; }
    static GuardProxy proxy(Activity a, HostPolicy p, GuardProxy.Log log) throws IOException { return new GuardProxy(p, log); }
}
