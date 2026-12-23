package app.guard.web;

import static org.junit.Assert.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;

public class PageScriptTest {
    private static List<String> files() throws Exception {
        List<String> out = new ArrayList<>();
        for (String f : PageScript.FILES) out.add(new String(Files.readAllBytes(Path.of("src/main/assets", f)), "UTF-8"));
        return out;
    }

    @Test public void wordsAndSwitchAreFilledIn() throws Exception {
        String s = PageScript.build(files(), PageScript.words(" garden \n\n a b\n"), List.of());
        assertTrue(s.contains("const WORDS = [\"garden\",\"a b\"];"));
        assertTrue(s.contains("const REPORTS = [];"));
        assertFalse(s.contains("/*END*/"));
    }

    @Test public void aWordNeverBecomesCode() throws Exception {
        String s = PageScript.build(files(), List.of("\"];alert(1)//", "a\u2028b", "\\", "/*REPORTS*/[]/*END*/"), List.of("/ajax/bz"));
        assertTrue(s.contains("\\\"];alert(1)//"));
        assertFalse(s.contains("\u2028"));
        assertTrue(s.contains("const REPORTS = [\"/ajax/bz\"];"));
    }

    @Test(expected = IllegalStateException.class) public void lostPlaceholderIsNoticed() { PageScript.build(List.of("x"), List.of(), List.of()); }
}
