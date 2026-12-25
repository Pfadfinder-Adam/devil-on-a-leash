package app.guard.web;

import android.webkit.WebChromeClient.FileChooserParams;
import java.util.Locale;

/**
 * Decides whether a question of the page for files may become a choice of photos.
 * Takes: the switch of the user, the way the page asks (one, several, a folder, saving), the kinds of files it accepts.
 * Gives: REFUSE, ONE or SEVERAL.
 * Errors: none; what is not known is refused.
 * Proved by: PhotoRulesTest.
 * Not inside: the choice itself (MainActivity), the clean copy (PhotoCopy).
 */
final class PhotoRules {
    enum Answer { REFUSE, ONE, SEVERAL }

    /** Instagram takes at most 10 photos (seen in posts); more would only make copies for nothing. */
    static final int MOST = 10;

    private PhotoRules() {}

    static Answer answer(boolean allowed, int mode, String[] kinds) {
        if (!allowed || !takesPhotos(kinds)) return Answer.REFUSE;
        if (mode == FileChooserParams.MODE_OPEN) return Answer.ONE;
        return mode == FileChooserParams.MODE_OPEN_MULTIPLE ? Answer.SEVERAL : Answer.REFUSE;
    }

    /** DOL hands over JPEG only. No list means: the page takes everything. */
    private static boolean takesPhotos(String[] kinds) {
        boolean any = false;
        if (kinds != null) for (String list : kinds) if (list != null) for (String k : list.split(",")) {
            String kind = k.trim().toLowerCase(Locale.ROOT);
            if (kind.isEmpty()) continue;
            any = true;
            if (kind.equals("*/*") || kind.equals("image/*") || kind.equals("image/jpeg") || kind.equals("image/jpg") || kind.equals(".jpg") || kind.equals(".jpeg")) return true;
        }
        return !any;
    }
}
