package app.guard.web;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;

/** Test builds only: a bare WebView without the guard, to tell a fault of the guard from a fault of the test device. */
public final class PlainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView.setDataDirectorySuffix("plain");
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        setContentView(w);
        w.loadData("<h1>plain</h1><script>setInterval(()=>{document.title=Date.now()},1000)</script>", "text/html", "utf-8");
    }
}
