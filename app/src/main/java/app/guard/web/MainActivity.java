package app.guard.web;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The only screen: a bar with the menu, and the Instagram website under it. Joins the other modules, decides nothing itself.
 * Takes: taps of the user, questions of the web engine.
 * Gives: the page, the menu, the dialogs.
 * Errors: a too old web engine or no gate shows a message and loads nothing.
 * Proved by: ManifestTest (its settings); the screen itself only on a phone.
 * Not inside: rules for hosts (HostPolicy), addresses (Steps), refusals (Refusals), engine settings (WebLocks), the page script (PageScript), the report text (Report).
 */
public final class MainActivity extends Activity {
    private static final String HOME = "https://www.instagram.com/";

    private final HostPolicy policy = new HostPolicy();
    private final Map<String, Integer> blocked = new TreeMap<>();
    private SharedPreferences prefs;
    private GuardProxy proxy;
    private WebView web;
    private LinearLayout root;
    private TextView bar;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenDone;
    private ScriptHandler script;
    private volatile boolean blockReports;
    private final RestartLimit restarts = new RestartLimit();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("guard", MODE_PRIVATE);
        blockReports = prefs.getBoolean("reports", true);
        buildScreen();
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
                || !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            tooOld();
            return;
        }
        try {
            proxy = Variant.proxy(this, policy, host -> runOnUiThread(() -> count(host)));
        } catch (IOException e) {
            tooOld();
            return;
        }
        // Everything goes through the gate, also addresses inside the phone. No direct way is added.
        ProxyConfig gate = new ProxyConfig.Builder().addProxyRule("127.0.0.1:" + proxy.port()).removeImplicitRules().build();
        ProxyController.getInstance().setProxyOverride(gate, this::runOnUiThread, () -> {
            if (isDestroyed()) return;
            openWeb();
            web.loadUrl(Variant.startPage(this, HOME));
        });
    }

    private void tooOld() {
        new AlertDialog.Builder(this).setTitle(R.string.old_title).setMessage(R.string.old_text)
                .setPositiveButton(R.string.close, (d, w) -> finish()).setCancelable(false).show();
    }

    // ---------- screen ----------

    private void buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        bar = new TextView(this);
        bar.setText(R.string.bar);
        bar.setTextSize(13);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), 0, dp(16), 0);
        bar.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.shield, 0, 0, 0);
        bar.setCompoundDrawablePadding(dp(8));
        bar.setOnClickListener(v -> menu());
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });
        setContentView(root);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void count(String host) {
        blocked.merge(host, 1, Integer::sum);
        showCount();
    }

    private void showCount() {
        int n = 0;
        for (int c : blocked.values()) n += c;
        bar.setText(n == 0 ? getString(R.string.bar) : getString(R.string.bar_blocked, n));
    }

    private void toast(int text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }

    // ---------- the page ----------

    private void openWeb() {
        web = new WebView(this);
        WebLocks.lock(web.getSettings());
        WebLocks.hideDevice(web.getSettings());
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        installScript();
        web.setWebViewClient(new Page());
        web.setWebChromeClient(new Chrome());
        ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowFileAccess(false);
        ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowContentAccess(false);
        ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r) { return filter(r); }
        });
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    }

    private void installScript() {
        if (script != null) script.remove();
        List<String> files = new ArrayList<>();
        for (String name : PageScript.FILES) files.add(asset(name));
        String text = PageScript.build(files, PageScript.words(prefs.getString("words", "")), blockReports ? HostPolicy.REPORTS : List.of());
        script = WebViewCompat.addDocumentStartJavaScript(web, text, Collections.singleton("*"));
    }

    private String asset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) >= 0; ) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e); // The file is part of the app.
        }
    }

    /** Second lock behind the gate: usage reports travel to a host that is needed for the feed too. */
    private WebResourceResponse filter(WebResourceRequest r) {
        Uri u = r.getUrl();
        if (blockReports && HostPolicy.isInstagram(u.getHost()) && HostPolicy.isReport(u.getPath())) {
            runOnUiThread(() -> count(u.getHost() + u.getPath()));
            return new WebResourceResponse("text/plain", "utf-8", 200, "OK", Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }
        return null;
    }

    private final class Page extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return filter(r); }

        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            Steps.Step step = Steps.next(u.toString(), u.getScheme(), u.getHost(), r.isForMainFrame(), policy);
            switch (step.kind) {
                case STAY: return false;
                case REFUSE: break;
                case REFUSE_APP: toast(R.string.link_app); break;
                case INSIDE: v.loadUrl(step.url); break;
                case ASK: askToLeave(step.url); break;
            }
            return true;
        }

        @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
            if (r.isForMainFrame()) toast(R.string.offline);
        }

        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            root.removeView(v);
            v.destroy();
            script = null;
            openWeb();
            if (restarts.mayRestart(SystemClock.elapsedRealtime())) web.loadUrl(HOME);
            else toast(R.string.crashed);
            return true;
        }
    }

    private void askToLeave(String url) {
        new AlertDialog.Builder(this).setTitle(R.string.link_title).setMessage(getString(R.string.link_text, url))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.link_open, (d, w) -> openBrowser(url)).show();
    }

    private void openBrowser(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException e) {
            toast(R.string.link_none);
        }
    }

    private final class Chrome extends Refusals {
        Chrome() { super(() -> toast(R.string.file_off)); }

        @Override public void onShowCustomView(View v, CustomViewCallback done) {
            if (fullscreen != null) { done.onCustomViewHidden(); return; }
            fullscreen = v;
            fullscreenDone = done;
            v.setBackgroundColor(0xFF000000);
            ((FrameLayout) getWindow().getDecorView()).addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bars(false);
        }

        @Override public void onHideCustomView() { leaveFullscreen(); }
    }

    private void leaveFullscreen() {
        if (fullscreen == null) return;
        ((FrameLayout) getWindow().getDecorView()).removeView(fullscreen);
        fullscreen = null;
        fullscreenDone.onCustomViewHidden();
        bars(true);
    }

    private void bars(boolean show) {
        if (Build.VERSION.SDK_INT < 30) return;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        if (show) c.show(WindowInsets.Type.systemBars());
        else c.hide(WindowInsets.Type.systemBars());
    }

    // ---------- menu ----------

    private void menu() {
        if (web == null) return;
        CharSequence[] items = {
                getString(R.string.menu_home), getString(R.string.menu_reload), getString(R.string.menu_words), getString(R.string.menu_blocked),
                getString(blockReports ? R.string.menu_reports_on : R.string.menu_reports_off), getString(R.string.menu_erase), getString(R.string.menu_report), getString(R.string.menu_about)};
        new AlertDialog.Builder(this).setTitle(R.string.app_name).setItems(items, (d, i) -> {
            switch (i) {
                case 0: web.loadUrl(HOME); break;
                case 1: web.reload(); break;
                case 2: editWords(); break;
                case 3: showBlocked(); break;
                case 4: switchReports(); break;
                case 5: erase(); break;
                case 6: askWhat(); break;
                default: new AlertDialog.Builder(this).setTitle(R.string.about_title).setMessage(R.string.about_text).setPositiveButton(R.string.close, null).show();
            }
        }).show();
    }

    private void editWords() {
        EditText field = new EditText(this);
        field.setText(prefs.getString("words", ""));
        field.setMinLines(4);
        field.setGravity(Gravity.TOP | Gravity.START);
        // The keyboard is asked not to learn these words.
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        box.addView(field);
        new AlertDialog.Builder(this).setTitle(R.string.words_title).setMessage(R.string.words_help).setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    prefs.edit().putString("words", field.getText().toString()).apply();
                    installScript();
                    web.reload();
                }).show();
    }

    private void showBlocked() {
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(R.string.blocked_title).setPositiveButton(R.string.close, null);
        if (blocked.isEmpty()) { b.setMessage(R.string.blocked_none).show(); return; }
        List<String> hosts = new ArrayList<>(blocked.keySet());
        CharSequence[] rows = new CharSequence[hosts.size()];
        for (int i = 0; i < rows.length; i++) rows[i] = hosts.get(i) + "  ×" + blocked.get(hosts.get(i));
        TextView help = new TextView(this);
        help.setText(R.string.blocked_help);
        help.setPadding(dp(24), dp(8), dp(24), dp(8));
        b.setView(help).setItems(rows, (d, i) -> {
            String host = hosts.get(i);
            if (host.contains("/")) { switchReports(); return; }
            new AlertDialog.Builder(this).setTitle(getString(R.string.allow_title, host)).setMessage(R.string.allow_text)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.allow, (x, y) -> { policy.allowForSession(host); web.reload(); }).show();
        }).show();
    }

    private void switchReports() {
        blockReports = !blockReports;
        prefs.edit().putBoolean("reports", blockReports).apply();
        toast(blockReports ? R.string.menu_reports_on : R.string.menu_reports_off);
        installScript();
        web.reload();
    }

    private void askWhat() {
        Report.What[] all = Report.What.values();
        new AlertDialog.Builder(this).setTitle(R.string.report_title).setItems(R.array.report_what, (d, i) -> showReport(all[i]))
                .setNegativeButton(R.string.cancel, null).show();
    }

    /** The user sees every letter before anything opens. */
    private void showReport(Report.What what) {
        String version = getString(R.string.version);
        String text = Report.title(what) + "\n\n" + Report.body(what, version, Build.VERSION.RELEASE);
        new AlertDialog.Builder(this).setTitle(R.string.report_title).setMessage(text + "\n\n" + getString(R.string.report_help))
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.report_copy, (d, w) -> {
                    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("DOL", text));
                    toast(R.string.report_copied);
                })
                .setPositiveButton(R.string.report_open, (d, w) -> openBrowser(Report.address(what, version, Build.VERSION.RELEASE))).show();
    }

    private void erase() {
        new AlertDialog.Builder(this).setTitle(R.string.erase_title).setMessage(R.string.erase_text)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.erase, (d, w) -> {
                    WebStorage.getInstance().deleteAllData();
                    web.clearCache(true);
                    web.clearHistory();
                    CookieManager.getInstance().removeAllCookies(ok -> {
                        CookieManager.getInstance().flush();
                        web.loadUrl(HOME);
                    });
                }).show();
    }

    // ---------- leaving and coming back ----------

    @Override protected void onStart() {
        super.onStart();
        if (proxy != null) proxy.setPaused(false);
        if (web != null) { web.resumeTimers(); web.onResume(); }
    }

    @Override protected void onStop() {
        if (web != null) { web.onPause(); web.pauseTimers(); }
        if (proxy != null) proxy.setPaused(true);
        CookieManager.getInstance().flush();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (web != null) { root.removeView(web); web.destroy(); }
        if (proxy != null) proxy.close();
        super.onDestroy();
    }

    @SuppressLint("GestureBackNavigation") // Back is only used to go back inside the page.
    @Override public void onBackPressed() {
        if (fullscreen != null) leaveFullscreen();
        else if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
