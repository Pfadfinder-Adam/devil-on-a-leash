package app.guard.web;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import android.net.Uri;
import android.webkit.*;
import org.junit.Test;

public class RefusalsTest {
    private int told;
    private boolean allowed;
    private final Refusals r = new Refusals((done, p) -> allowed, () -> told++);

    @Test public void microphoneAndCameraAreDenied() {
        PermissionRequest q = mock(PermissionRequest.class);
        r.onPermissionRequest(q);
        verify(q).deny();
        verify(q, never()).grant(any());
    }

    @Test public void locationIsDeniedAndNotRemembered() {
        GeolocationPermissions.Callback c = mock(GeolocationPermissions.Callback.class);
        r.onGeolocationPermissionsShowPrompt("https://www.instagram.com", c);
        verify(c).invoke("https://www.instagram.com", false, false);
    }

    @SuppressWarnings("unchecked") @Test public void filesAreDeniedAndTheUserIsTold() {
        ValueCallback<Uri[]> done = mock(ValueCallback.class);
        assertTrue(r.onShowFileChooser(null, done, null));
        verify(done).onReceiveValue(null);
        assertEquals(1, told);
    }

    @SuppressWarnings("unchecked") @Test public void allowedPhotosAreAnsweredLater() {
        allowed = true;
        ValueCallback<Uri[]> done = mock(ValueCallback.class);
        assertTrue(r.onShowFileChooser(null, done, null));
        verifyNoInteractions(done);
        assertEquals(0, told);
    }

    @Test public void noNewWindows() { assertFalse(r.onCreateWindow(null, false, true, null)); }
}
