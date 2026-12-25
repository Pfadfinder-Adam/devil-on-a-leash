package app.guard.web;

import android.net.Uri;
import android.os.Message;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

/**
 * Says no to everything the page may ask Android for: microphone, camera, location, files, new windows.
 * One exception: photos, when the user allowed them. The choice then belongs to somebody else (Photos).
 * Takes: who may take over a question for files, what to do when it was refused (tell the user).
 * Gives: a refusal to each other question; the page never waits for an answer.
 * Errors: none.
 * Proved by: RefusalsTest.
 * Not inside: network (GuardProxy), features removed from the page itself (assets/locks.js).
 */
class Refusals extends WebChromeClient {
    interface Photos {
        /** True: taken over, the answer comes later. False: refuse. */
        boolean take(ValueCallback<Uri[]> done, FileChooserParams p);
    }

    private final Photos photos;
    private final Runnable refused;

    Refusals(Photos photos, Runnable refused) { this.photos = photos; this.refused = refused; }

    @Override public final void onPermissionRequest(PermissionRequest r) { r.deny(); }

    @Override public final void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback c) { c.invoke(origin, false, false); }

    @Override public final boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> done, FileChooserParams p) {
        if (photos.take(done, p)) return true;
        done.onReceiveValue(null);
        refused.run();
        return true;
    }

    @Override public final boolean onCreateWindow(WebView v, boolean dialog, boolean user, Message m) { return false; }
}
