package app.guard.web;

import static org.junit.Assert.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import org.junit.Test;

/** Guards for mistakes already made once, and for promises made to the user. */
public class ManifestTest {
    private static String read(String p) throws Exception { return new String(Files.readAllBytes(Path.of("src/main", p)), "UTF-8"); }

    @Test public void onlyTheInternetPermission() throws Exception {
        Matcher m = Pattern.compile("<uses-permission[^>]*>").matcher(read("AndroidManifest.xml"));
        while (m.find()) assertTrue(m.group(), m.group().contains("permission.INTERNET") || m.group().contains("tools:node=\"remove\""));
        assertTrue(read("AndroidManifest.xml").contains("android:allowBackup=\"false\""));
    }

    /** No part starts with the phone, looks for other apps or can be woken by them. */
    @Test public void nothingStartsByItselfAndNoOtherAppsAreLookedFor() throws Exception {
        String m = read("AndroidManifest.xml");
        for (String no : new String[]{"<receiver", "<service", "<queries", "BOOT_COMPLETED", "sharedUserId"}) assertFalse(no, m.contains(no));
        assertEquals(2, m.split("<activity").length);
        assertEquals("one provider: clean copies of photos, closed for other apps", 2, m.split("<provider").length);
        assertTrue(m.matches("(?s).*<provider android:name=\"\\.PhotoProvider\"[^>]*android:exported=\"false\" android:grantUriPermissions=\"false\" />.*"));
        assertTrue(m.contains("android:authorities=\"" + PhotoProvider.AUTHORITY + "\""));
    }

    /** Photos are off until the user allows them, and the original is never handed to the page. */
    @Test public void photosAreOffAtFirstAndOnlyCopiesGoOut() throws Exception {
        String a = read("java/app/guard/web/MainActivity.java");
        assertTrue(a.contains("prefs.getBoolean(\"photos\", false)"));
        assertTrue(a.contains("clean.add(PhotoProvider.address(PhotoCopy.make("));
        assertFalse(a.contains("parseResult"));
    }

    /** Bug: Android 16 closed the app at "back" instead of going back in the page. */
    @Test public void backButtonReachesTheApp() throws Exception { assertTrue(read("AndroidManifest.xml").contains("android:enableOnBackInvokedCallback=\"false\"")); }

    /** Bug: the system drew a second title bar over ours. */
    @Test public void noSecondTitleBar() throws Exception {
        assertTrue(read("res/values/styles.xml").contains("<item name=\"android:windowNoTitle\">true</item>"));
        assertTrue(read("res/values/styles.xml").contains("<item name=\"android:windowActionBar\">false</item>"));
    }

    @Test public void theNameAndTheWarningAreThere() throws Exception {
        String s = read("res/values/strings.xml");
        assertTrue(s.contains("<string name=\"app_name\">Devil on a Leash</string>"));
        assertFalse("old name left", s.replace("menu_", "").contains("Guard"));
        assertTrue(s.contains("connected with Instagram or Meta"));
        assertTrue(s.contains("can limit or close an account"));
    }

    @Test public void everyModuleHasItsCard() throws Exception {
        List<Path> all;
        try (Stream<Path> a = Files.walk(Path.of("src/main/java")); Stream<Path> b = Files.list(Path.of("src/main/assets"))) { all = Stream.concat(a, b).filter(Files::isRegularFile).collect(Collectors.toList()); }
        assertTrue(all.size() >= 12);
        for (Path p : all) for (String line : new String[]{"Takes:", "Gives:", "Errors:", "Proved by:", "Not inside:"}) assertTrue(p + " " + line, new String(Files.readAllBytes(p), "UTF-8").contains(line));
    }
}
