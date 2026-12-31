package com.luach.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;
    private int search;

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

    /** Coming back to the app, even when it was never closed, opens this month. */
    @Override protected void onRestart() {
        super.onRestart();
        web.evaluateJavascript("window.luachHome&&luachHome()", null);
    }

    private boolean may(String permission) { return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code == 2) find();
    }

    /** Looks up where the phone is, once, for the minyan search. */
    private void find() {
        search++;
        boolean fine = may(Manifest.permission.ACCESS_FINE_LOCATION);
        if (!fine && !may(Manifest.permission.ACCESS_COARSE_LOCATION)) { place(null); return; }
        try {
            LocationManager m = getSystemService(LocationManager.class);
            Location best = null;
            for (String p : m.getProviders(true)) {
                Location l = m.getLastKnownLocation(p);
                if (l != null && System.currentTimeMillis() - l.getTime() < 300000 && (best == null || l.getAccuracy() < best.getAccuracy())) best = l;
            }
            if (best != null) { place(best); return; }
            boolean asked = false;
            for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
                if (!m.getProviders(true).contains(p)) continue;
                asked = true;
                m.requestSingleUpdate(p, new LocationListener() { // every method written out, for older Androids
                    @Override public void onLocationChanged(Location l) { place(l); }
                    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
                    @Override public void onProviderEnabled(String provider) {}
                    @Override public void onProviderDisabled(String provider) {}
                }, Looper.getMainLooper());
            }
            if (!asked) { place(null); return; }
            final int turn = ++search;
            web.postDelayed(() -> { if (turn == search) place(null); }, 6000); // too slow: the page uses the chosen city
        } catch (RuntimeException e) { place(null); }
    }

    private void place(Location l) {
        web.evaluateJavascript("window.luachAt&&luachAt(" + (l == null ? "null" : l.getLatitude() + "," + l.getLongitude() + "," + l.getAccuracy()) + ")", null);
    }

    /** The calendar page calls this with every reminder for the coming year. */
    public class Bridge {
        /** Asks for the location, with the phone's own permission question the first time. */
        @JavascriptInterface public void locate() {
            runOnUiThread(() -> {
                if (may(Manifest.permission.ACCESS_FINE_LOCATION) || may(Manifest.permission.ACCESS_COARSE_LOCATION)) find();
                else requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
            });
        }

        /** Opens the minyan list in the phone's browser. */
        @JavascriptInterface public boolean open(String url) {
            if (!url.startsWith("https://www.godaven.com/")) return false;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); return true; }
            catch (ActivityNotFoundException e) { return false; }
        }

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
