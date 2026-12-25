package app.guard.web;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;

/** The promise "no place, no time, no phone model" on real JPEG files with hidden data put in. */
public class JpegStripTest {
    private static final String[] SECRETS = {"GPSLatitude 52.5200", "2026:12:24 18:30:00", "SM-S931B", "http://ns.adobe.com/xap/1.0/", "my comment", "hidden video ftypmp42"};

    private static final String[] PHOTOS = {"one-pixel", "odd-size", "camera", "progressive", "gray", "restart-marks"};

    /** Kept as text, because some storages add their own hidden data to picture files. */
    private static byte[] photo(String name) throws IOException { return Base64.getMimeDecoder().decode(Files.readAllBytes(Path.of("src/test/resources/photos", name + ".txt"))); }

    /** Every pixel. Java's own reader is called by name, because Android's library, used to compile, does not have it. */
    private static int[] pixels(byte[] jpeg) throws Exception {
        Object i = Class.forName("javax.imageio.ImageIO").getMethod("read", InputStream.class).invoke(null, new ByteArrayInputStream(jpeg));
        Class<?> c = i.getClass();
        int w = (int) c.getMethod("getWidth").invoke(i), h = (int) c.getMethod("getHeight").invoke(i);
        int[] all = (int[]) c.getMethod("getRGB", int.class, int.class, int.class, int.class, int[].class, int.class, int.class).invoke(i, 0, 0, w, h, null, 0, w);
        int[] out = Arrays.copyOf(all, all.length + 1);
        out[all.length] = w;
        return out;
    }

    /** Puts a part with each secret behind the start of the file, and one behind its end. */
    private static byte[] withSecrets(byte[] jpeg) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(jpeg, 0, 2);
        int[] markers = {0xe1, 0xe2, 0xed, 0xe1, 0xfe, 0xef};
        for (int k = 0; k < SECRETS.length; k++) {
            byte[] t = ("Exif\0\0" + SECRETS[k]).getBytes(StandardCharsets.ISO_8859_1);
            b.write(0xff); b.write(0xff); b.write(markers[k]); b.write((t.length + 2) >> 8); b.write(t.length + 2); b.write(t);
        }
        b.write(jpeg, 2, jpeg.length - 2);
        for (String s : SECRETS) b.write(s.getBytes(StandardCharsets.ISO_8859_1));
        return b.toByteArray();
    }

    @Test public void hiddenDataIsGoneAndThePictureIsTheSame() throws Exception {
        for (String name : PHOTOS) {
            byte[] plain = photo(name);
            assertTrue(new String(plain, StandardCharsets.ISO_8859_1).contains("SM-S931B"));
            byte[] clean = JpegStrip.strip(withSecrets(plain));
            String text = new String(clean, StandardCharsets.ISO_8859_1);
            for (String secret : SECRETS) assertFalse(name + " " + secret, text.contains(secret));
            for (String word : new String[]{"Exif", "JFIF", "ICC_PROFILE", "samsung", "secret-note"}) assertFalse(name + " " + word, text.contains(word));
            assertArrayEquals(name, pixels(plain), pixels(clean));
            assertArrayEquals("twice changes nothing", clean, JpegStrip.strip(clean));
        }
    }

    @Test(timeout = 30000) public void brokenFilesAreRefusedAndNeverHang() throws Exception {
        byte[] good = withSecrets(photo("camera"));
        int end = good.length - String.join("", SECRETS).length();
        for (int cut = 0; cut < end; cut += cut < 2000 ? 1 : 37) {
            try { JpegStrip.strip(Arrays.copyOf(good, cut)); fail("cut at " + cut); } catch (IOException e) { /* right */ }
        }
        Random r = new Random(7);
        for (int k = 0; k < 20000; k++) {
            byte[] bad = good.clone();
            for (int n = 0; n < 3; n++) bad[r.nextInt(bad.length)] = (byte) r.nextInt(256);
            try { JpegStrip.strip(bad); } catch (IOException e) { /* also right: only an IOException is allowed */ }
        }
    }
}
