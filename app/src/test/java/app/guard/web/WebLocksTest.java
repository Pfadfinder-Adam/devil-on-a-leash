package app.guard.web;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import android.webkit.WebSettings;
import org.junit.Test;

public class WebLocksTest {
    @Test public void everythingIsLocked() {
        WebSettings s = mock(WebSettings.class);
        WebLocks.lock(s);
        verify(s).setAllowFileAccess(false);
        verify(s).setAllowContentAccess(false);
        verify(s).setGeolocationEnabled(false);
        verify(s).setSupportMultipleWindows(false);
        verify(s).setJavaScriptCanOpenWindowsAutomatically(false);
        verify(s).setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    }

    @Test public void thePhoneModelIsNotTold() {
        String ua = WebLocks.userAgent(WebLocks.major("Mozilla/5.0 (Linux; Android 16; SM-S931B Build/X; wv) AppleWebKit/537.36 Version/4.0 Chrome/143.0.7499.34 Mobile Safari/537.36"));
        assertTrue(ua.contains("Chrome/143.0.0.0"));
        for (String secret : new String[]{"SM-S931B", "Android 16", "wv", "7499"}) assertFalse(ua.contains(secret));
        assertEquals("140", WebLocks.major("strange"));
    }
}
