package com.enricolabarile.ventoevele.prototype;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;

/**
 * The whole app: one full-screen WebView showing the prototype's index.html,
 * copied into the APK's assets by the build (.github/workflows/android.yml).
 */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            w.getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(0x1b, 0x1a, 0x17));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);              // localStorage: the game's settings
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);                        // ignore the phone's font size setting
        web.setWebViewClient(new WebViewClient()); // keep links inside the app
        web.addJavascriptInterface(new Bridge(), "VVAndroid");
        setContentView(web);
        hideBars();

        if (saved != null) web.restoreState(saved);
        else web.loadUrl("file:///android_asset/game/index.html");
    }

    /** Vibration for the page: the WebView has no navigator.vibrate of its own. */
    private class Bridge {
        @JavascriptInterface
        public void vibrate(String json) {
            try {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v == null || !v.hasVibrator()) return;
                long[] parts;
                String t = json.trim();
                if (t.startsWith("[")) {
                    JSONArray a = new JSONArray(t);
                    parts = new long[a.length()];
                    for (int i = 0; i < a.length(); i++) parts[i] = Math.max(0, a.getLong(i));
                } else {
                    parts = new long[] { Math.max(0, (long) Double.parseDouble(t)) };
                }
                long total = 0;
                for (long p : parts) total += p;
                if (total == 0) { v.cancel(); return; }
                if (parts.length == 1) {
                    if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(parts[0], VibrationEffect.DEFAULT_AMPLITUDE));
                    else v.vibrate(parts[0]);
                } else {
                    // The web's pattern is on, off, on…; Android's starts with a pause.
                    long[] timings = new long[parts.length + 1];
                    timings[0] = 0;
                    System.arraycopy(parts, 0, timings, 1, parts.length);
                    if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(timings, -1));
                    else v.vibrate(timings, -1);
                }
            } catch (Exception ignored) { }
        }
    }

    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @Override protected void onPause() { super.onPause(); web.onPause(); }   // the page sees it's hidden: sound stops
    @Override protected void onResume() { super.onResume(); web.onResume(); hideBars(); }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
