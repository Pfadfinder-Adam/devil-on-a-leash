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
 * Takes: what to do when the page asked for a file (tell the user).
 * Gives: a refusal to each question; the page never waits for an answer.
 * Errors: none.
 * Proved by: RefusalsTest.
 * Not inside: network (GuardProxy), features removed from the page itself (assets/locks.js).
 */
class Refusals extends WebChromeClient {
    private final Runnable fileAsked;

    Refusals(Runnable fileAsked) { this.fileAsked = fileAsked; }

    @Override public final void onPermissionRequest(PermissionRequest r) { r.deny(); }

    @Override public final void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback c) { c.invoke(origin, false, false); }

    @Override public final boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> done, FileChooserParams p) {
        done.onReceiveValue(null);
        fileAsked.run();
        return true;
    }

    @Override public final boolean onCreateWindow(WebView v, boolean dialog, boolean user, Message m) { return false; }
}
