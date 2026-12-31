package com.luach.app;

import android.Manifest;
import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ringer.channel(this);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setTextZoom(100); // the month is sized to fit one screen, so the phone's font setting must not stretch it
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "LuachNative");
        web.setFitsSystemWindows(true);
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    /** The calendar page calls this with every reminder for the coming year. */
    public class Bridge {
        /** Opens the phone's print screen (or Save as PDF) with the page the calendar prepared. */
        @JavascriptInterface public void print(String name, boolean wide) {
            runOnUiThread(() -> {
                PrintAttributes a = new PrintAttributes.Builder()
                    .setMediaSize(wide ? PrintAttributes.MediaSize.UNKNOWN_LANDSCAPE : PrintAttributes.MediaSize.UNKNOWN_PORTRAIT).build();
                getSystemService(PrintManager.class).print(name, web.createPrintDocumentAdapter(name), a);
            });
        }

        /** Matches the phone's top bar to the page: light by day, dark after shkiah. */
        @JavascriptInterface public void dark(boolean on) {
            runOnUiThread(() -> {
                getWindow().setStatusBarColor(on ? 0xFF123A52 : 0xFFBFE4F7);
                getWindow().getDecorView().setSystemUiVisibility(on ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            });
        }

        @JavascriptInterface public void schedule(String json) { Ringer.replaceAll(getApplicationContext(), json); }

        /** A second copy of the planner and settings, kept outside the web view. */
        @JavascriptInterface public void save(String json) { Ringer.prefs(getApplicationContext()).edit().putString("store", json).apply(); }

        @JavascriptInterface public String load() { return Ringer.prefs(getApplicationContext()).getString("store", ""); }
    }
}
