package app.guard.web;

import static org.junit.Assert.*;

import java.net.*;
import java.nio.file.*;
import org.junit.Test;

public class ReportTest {
    @Test public void onlyThreeFactsForEachChoice() throws Exception {
        String[] androids = {"10", "11", "12", "13", "14", "15", "16", "17", "8.1.0", "Baklava", "", null, "16 (SM-S931B)\nname: x", "1&body=evil#x", "привет", "a".repeat(200)};
        try (Cases c = new Cases("report-button")) {
            for (Report.What w : Report.What.values()) for (String a : androids) c.is(w + " on Android " + a, () -> {
                String body = Report.body(w, "0.5", a);
                URI u = new URI(Report.address(w, "0.5", a));
                String[] q = u.getRawQuery().split("&");
                return body.matches("What does not work: [a-z ]+\\nDOL version: 0\\.5\\nAndroid version: [A-Za-z0-9.]{1,20}") && q.length == 2 && u.getRawFragment() == null
                        && u.toString().startsWith(Report.PAGE + "?") && URLDecoder.decode(q[0], "UTF-8").equals("title=" + Report.title(w)) && URLDecoder.decode(q[1], "UTF-8").equals("body=" + body);
            });
        }
    }

    /** The list on the screen and the list in the report must stay in the same order. */
    @Test public void screenAndReportSayTheSame() throws Exception {
        String s = new String(Files.readAllBytes(Path.of("src/main/res/values/strings.xml")), "UTF-8");
        String[] items = s.substring(s.indexOf("<string-array name=\"report_what\">"), s.indexOf("</string-array>")).split("<item>");
        assertEquals(Report.What.values().length, items.length - 1);
        for (Report.What w : Report.What.values()) assertEquals(w.words, items[w.ordinal() + 1].split("<")[0].toLowerCase());
    }

    /** DOL itself never contacts GitHub: the gate is closed for it. */
    @Test public void githubStaysClosedInside() { for (String h : new String[]{"github.com", "api.github.com", "www.github.com"}) assertFalse(new HostPolicy().hostAllowed(h)); }
}
