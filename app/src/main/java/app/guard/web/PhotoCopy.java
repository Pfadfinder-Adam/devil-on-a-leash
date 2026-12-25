package app.guard.web;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * Draws a chosen photo anew, so that the page gets the picture and nothing about it.
 * Takes: the address of one chosen photo, the folder for copies.
 * Gives: a new JPEG file with a random name; the photo in the gallery is only read.
 * Errors: IOException when Android cannot read the picture; no file is left behind.
 * Proved by: JpegStripTest (the hidden data), PhotoRulesTest (the size); the drawing only on a phone.
 * Not inside: who may read the copy (PhotoProvider), the choice (MainActivity).
 */
final class PhotoCopy {
    /** Longest side. Instagram shows less than this. */
    static final int LONGEST = 2560;

    private PhotoCopy() {}

    static File make(ContentResolver from, Uri photo, File folder) throws IOException {
        Bitmap b;
        try {
            // The decoder turns the picture upright; the note about turning is hidden data too and goes away.
            b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(from, photo), (d, info, src) -> {
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
                int[] size = size(info.getSize().getWidth(), info.getSize().getHeight());
                d.setTargetSize(size[0], size[1]);
            });
        } catch (RuntimeException | OutOfMemoryError e) { // SecurityException, or a picture the decoder gives up on.
            throw new IOException(e);
        }
        Bitmap flat = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(flat);
        c.drawColor(Color.WHITE); // JPEG has no see-through parts; without this they turn black.
        c.drawBitmap(b, 0, 0, null);
        b.recycle();
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        boolean done = flat.compress(Bitmap.CompressFormat.JPEG, 95, jpeg);
        flat.recycle();
        if (!done) throw new IOException("not drawn");
        byte[] clean = JpegStrip.strip(jpeg.toByteArray());
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("no folder");
        File f = new File(folder, UUID.randomUUID() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(clean);
        } catch (IOException e) {
            f.delete();
            throw e;
        }
        return f;
    }

    static int[] size(int w, int h) {
        int longest = Math.max(w, h);
        if (longest <= LONGEST) return new int[]{w, h};
        return new int[]{Math.max(1, (int) ((long) w * LONGEST / longest)), Math.max(1, (int) ((long) h * LONGEST / longest))};
    }

    static void deleteAll(File folder) {
        File[] all = folder.listFiles();
        if (all != null) for (File f : all) f.delete();
    }
}
