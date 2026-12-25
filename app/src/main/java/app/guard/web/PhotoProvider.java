package app.guard.web;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Hands the clean copies to the web engine inside DOL. Closed for other apps (manifest: exported="false").
 * Takes: an address made by address().
 * Gives: the bytes of that copy, read only, always under the name photo.jpg.
 * Errors: FileNotFoundException for every other address.
 * Proved by: PhotoProviderTest, ManifestTest.
 * Not inside: making the copies (PhotoCopy).
 */
public final class PhotoProvider extends ContentProvider {
    static final String AUTHORITY = "app.guard.web.photos";
    private static final Pattern NAME = Pattern.compile("[0-9a-f-]{36}\\.jpg");

    static File folder(Context c) { return new File(c.getCacheDir(), "photos"); }

    static Uri address(File copy) { return Uri.parse("content://" + AUTHORITY + "/" + copy.getName()); }

    /** Only the plain name of a copy; no way up into other folders. */
    static File find(File folder, List<String> path) throws FileNotFoundException {
        if (path.size() != 1 || !NAME.matcher(path.get(0)).matches()) throw new FileNotFoundException();
        File f = new File(folder, path.get(0));
        if (!f.isFile()) throw new FileNotFoundException();
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri u) { return "image/jpeg"; }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("read only");
        return ParcelFileDescriptor.open(find(folder(getContext()), u.getPathSegments()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri u, String[] columns, String where, String[] args, String order) {
        String[] names = columns == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : columns;
        MatrixCursor c = new MatrixCursor(names, 1);
        try {
            File f = find(folder(getContext()), u.getPathSegments());
            Object[] row = new Object[names.length];
            for (int i = 0; i < names.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(names[i])) row[i] = "photo.jpg";
                else if (OpenableColumns.SIZE.equals(names[i])) row[i] = f.length();
                else if ("mime_type".equals(names[i])) row[i] = "image/jpeg";
            }
            c.addRow(row);
        } catch (FileNotFoundException e) { /* no row: there is no such copy */ }
        return c;
    }

    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String where, String[] args) { return 0; }
    @Override public int update(Uri u, ContentValues v, String where, String[] args) { return 0; }
}
