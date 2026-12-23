package app.guard.web;

import android.annotation.SuppressLint;
import android.webkit.WebSettings;

import androidx.webkit.UserAgentMetadata;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.WebViewMediaIntegrityApiStatusConfig;

import java.util.Collections;

/**
 * The settings of the web engine: no files, no location, no new windows, no phone model.
 * Takes: the settings of a new WebView.
 * Gives: the same settings, locked.
 * Errors: none; a lock the installed web engine does not know is skipped (the gate still holds).
 * Proved by: WebLocksTest (lock and userAgent; hide needs a real web engine, checked only on a phone).
 * Not inside: answers to questions of the page (Refusals), network (GuardProxy).
 */
final class WebLocks {
    private WebLocks() {}

    @SuppressLint("SetJavaScriptEnabled") // The Instagram website does not work without it.
    static void lock(WebSettings s) {
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false); // Instagram starts videos without sound.
    }

    /** The site learns "an Android phone", not the model and the exact system version. */
    @SuppressLint("RestrictedApi") // The feature name is not public yet; the setting itself is.
    static void hideDevice(WebSettings s) {
        String major = major(s.getUserAgentString());
        s.setUserAgentString(userAgent(major));
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            WebSettingsCompat.setUserAgentMetadata(s, new UserAgentMetadata.Builder(WebSettingsCompat.getUserAgentMetadata(s))
                    .setModel("").setPlatform("Android").setPlatformVersion("").setArchitecture("").setFullVersion(major + ".0.0.0").build());
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, Collections.emptySet());
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEBVIEW_MEDIA_INTEGRITY_API_STATUS)) {
            WebSettingsCompat.setWebViewMediaIntegrityApiStatus(s, new WebViewMediaIntegrityApiStatusConfig.Builder(
                    WebViewMediaIntegrityApiStatusConfig.WEBVIEW_MEDIA_INTEGRITY_API_DISABLED).build());
        }
    }

    static String major(String ua) {
        int at = ua.indexOf("Chrome/");
        int dot = ua.indexOf('.', Math.max(at, 0));
        return at >= 0 && dot > at ? ua.substring(at + 7, dot) : "140";
    }

    static String userAgent(String major) {
        return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + major + ".0.0.0 Mobile Safari/537.36";
    }
}
