package app.guard.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Keeps only the picture of a JPEG file. Place, time, camera, texts, small previews and anything after the picture are left out.
 * Takes: the bytes of a JPEG file.
 * Gives: a JPEG with the same picture and no other part.
 * Errors: IOException when the file is not a complete JPEG; then nothing is handed over.
 * Proved by: JpegStripTest.
 * Not inside: turning and shrinking the picture (PhotoCopy).
 */
final class JpegStrip {
    private JpegStrip() {}

    static byte[] strip(byte[] in) throws IOException {
        if (in.length < 4 || at(in, 0) != 0xff || at(in, 1) != 0xd8) throw new IOException("not a JPEG");
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, 2);
        boolean picture = false;
        int i = 2;
        while (true) {
            if (at(in, i) != 0xff) throw new IOException("marker missing");
            while (at(in, i + 1) == 0xff) i++; // Filling bytes are allowed before a marker.
            int marker = at(in, i + 1);
            if (marker == 0xd9) {
                if (!picture) throw new IOException("no picture");
                out.write(in, i, 2);
                return out.toByteArray(); // Whatever follows, such as a hidden video, is dropped.
            }
            int end = i + 2 + ((at(in, i + 2) << 8) | at(in, i + 3));
            if (end < i + 4 || end > in.length) throw new IOException("broken part");
            if (marker == 0xda) { // The picture itself runs until the next real marker.
                picture = true;
                while (!(at(in, end) == 0xff && at(in, end + 1) != 0 && at(in, end + 1) != 0xff && (at(in, end + 1) & 0xf8) != 0xd0)) end++;
            }
            if (needed(marker)) out.write(in, i, end - i);
            i = end;
        }
    }

    /** Tables (DHT, DQT, DRI), size of the picture (SOF) and the picture (SOS). APP and comment parts are not needed. */
    private static boolean needed(int m) { return (m >= 0xc0 && m <= 0xcf && m != 0xc8) || m == 0xda || m == 0xdb || m == 0xdd; }

    private static int at(byte[] b, int i) throws IOException {
        if (i >= b.length) throw new IOException("file ends too early");
        return b[i] & 0xff;
    }
}
