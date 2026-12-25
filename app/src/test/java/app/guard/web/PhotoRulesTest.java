package app.guard.web;

import static app.guard.web.PhotoRules.Answer.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class PhotoRulesTest {
    private static final String[][] YES = {null, {}, {""}, {null}, {"image/*"}, {"image/jpeg"}, {"IMAGE/JPEG"}, {".jpg"}, {"*/*"}, {"image/avif,image/jpeg,image/png"}, {"video/mp4", "image/jpeg"}, {" .jpeg "}};
    private static final String[][] NO = {{"video/*"}, {"video/mp4", ".mov"}, {"audio/*"}, {"image/png"}, {"application/pdf"}, {".jpg.exe"}, {"text/vcard"}};

    @Test public void withoutTheSwitchNothing() { for (String[] k : YES) for (int m = -1; m < 5; m++) assertEquals(REFUSE, PhotoRules.answer(false, m, k)); }

    @Test public void onlyPhotosAndNeverAFolderOrSaving() {
        for (String[] k : YES) {
            assertEquals(ONE, PhotoRules.answer(true, 0, k));
            assertEquals(SEVERAL, PhotoRules.answer(true, 1, k));
            for (int m : new int[]{-1, 2, 3, 4}) assertEquals(REFUSE, PhotoRules.answer(true, m, k));
        }
        for (String[] k : NO) for (int m = 0; m < 4; m++) assertEquals(REFUSE, PhotoRules.answer(true, m, k));
    }

    @Test public void largePhotosShrinkAndKeepTheirShape() {
        assertArrayEquals(new int[]{1080, 1920}, PhotoCopy.size(1080, 1920));
        assertArrayEquals(new int[]{2560, 1920}, PhotoCopy.size(16320, 12240));
        assertArrayEquals(new int[]{1, 2560}, PhotoCopy.size(1, 100000));
    }

    @Test public void metaUploadAddressIsKnownAndStaysClosed() {
        HostPolicy p = new HostPolicy();
        for (String h : new String[]{"rupload.facebook.com", "RUPLOAD.facebook.com.", "rupload-fra3-1.up.facebook.com"}) { assertTrue(h, HostPolicy.isPhotoUpload(h)); assertFalse(h, p.hostAllowed(h)); }
        for (String h : new String[]{"www.facebook.com", "rupload.facebook.com.evil.com", "ruploadx.facebook.com", "graph.facebook.com", "", null}) assertFalse(h, HostPolicy.isPhotoUpload(h));
    }
}
