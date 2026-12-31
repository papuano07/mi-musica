package com.papuano.mimusica;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.IOException;

public class MainActivity extends Activity {
    private static final int PICK = 1;
    private WebView web;
    private ValueCallback<Uri[]> pending;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(0xFF121016);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "Android");

        // La página se sirve desde la propia app con un origen https para que se guarden los datos.
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!"app.local".equals(r.getUrl().getHost())) return null;
                try {
                    return new WebResourceResponse("text/html", "UTF-8", getAssets().open("index.html"));
                } catch (IOException e) {
                    return null;
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                String[] accept = p.getAcceptTypes();
                if (accept.length > 0 && accept[0].startsWith("image/")) {
                    i.setType("image/*"); // fondo personalizado, sin permisos de almacenamiento
                } else {
                    i.setType("*/*");
                    i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"audio/*", "video/webm", "application/ogg"});
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try {
                    startActivityForResult(i, PICK);
                } catch (ActivityNotFoundException e) {
                    pending = null;
                    return false;
                }
                return true;
            }
        });

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
        }
        Headset.player = c -> web.evaluateJavascript("control('" + c + "')", null);
        web.loadUrl("https://app.local/");
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        return Headset.handle(this, e) || super.dispatchKeyEvent(e);
    }

    private class Bridge {
        @JavascriptInterface
        public void song(String name, String artist, String art) {
            runOnUiThread(() -> PlaybackService.setSong(name, artist, art));
        }

        // Abre la búsqueda de la canción en Spotify (o en el navegador si no está instalado).
        @JavascriptInterface
        public void spotify(String query) {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://open.spotify.com/search/" + Uri.encode(query))));
                } catch (ActivityNotFoundException e) {
                    // No hay ninguna app que abra enlaces.
                }
            });
        }

        @JavascriptInterface
        public void progress(double at, double total) {
            runOnUiThread(() -> PlaybackService.setProgress((long) at, (long) total));
        }

        @JavascriptInterface
        public void paused() {
            runOnUiThread(() -> PlaybackService.setPlaying(false));
        }

        @JavascriptInterface
        public void playing() {
            runOnUiThread(() -> {
                PlaybackService.setPlaying(true);
                if (PlaybackService.running) return;
                try {
                    startForegroundService(new Intent(MainActivity.this, PlaybackService.class));
                } catch (IllegalStateException e) {
                    // Android no permite iniciarlo en segundo plano; se intenta en la siguiente canción.
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK || pending == null) return;
        Uri[] uris = null;
        if (result == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                uris = new Uri[data.getClipData().getItemCount()];
                for (int n = 0; n < uris.length; n++) uris[n] = data.getClipData().getItemAt(n).getUri();
            } else if (data.getData() != null) {
                uris = new Uri[] {data.getData()};
            }
        }
        pending.onReceiveValue(uris);
        pending = null;
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); // cierra la pantalla completa o los ajustes
        else moveTaskToBack(true); // La música sigue sonando
    }

    @Override
    protected void onDestroy() {
        Headset.player = null;
        stopService(new Intent(this, PlaybackService.class));
        web.destroy();
        super.onDestroy();
    }
}
