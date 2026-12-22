package com.papuano.mimusica.online;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private static final String API = "https://api.openverse.org/v1/audio/?";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(0xFF121016);
        setContentView(web);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return true; // la app nunca navega fuera de su página
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!"app.local".equals(u.getHost())) return null;
                try {
                    if ("/buscar".equals(u.getPath())) return search(u.getEncodedQuery());
                    return new WebResourceResponse("text/html", "UTF-8", getAssets().open("index.html"));
                } catch (IOException e) {
                    return null;
                }
            }
        });
        web.loadUrl("https://app.local/");
    }

    /** La búsqueda se pide desde Java para no depender de los permisos entre orígenes del navegador. */
    private WebResourceResponse search(String query) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(API + query).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "MiMusicaOnline/1.0 (github.com/papuano07/mi-musica)");
        int code = c.getResponseCode();
        WebResourceResponse res = new WebResourceResponse("application/json", "UTF-8",
                code == 200 ? c.getInputStream() : c.getErrorStream());
        if (code != 200) res.setStatusCodeAndReasonPhrase(code < 300 || code >= 400 ? code : 502, "Error");
        return res;
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private class Bridge {
        @JavascriptInterface
        public void download(String url, String name) {
            runOnUiThread(() -> {
                Uri u = Uri.parse(url);
                if (!"https".equals(u.getScheme())) {
                    toast("Este archivo no se puede descargar de forma segura.");
                    return;
                }
                if (Build.VERSION.SDK_INT < 29 && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] {"android.permission.WRITE_EXTERNAL_STORAGE"}, 1);
                    toast("Permite el acceso y vuelve a tocar Descargar.");
                    return;
                }
                String file = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
                try {
                    DownloadManager.Request r = new DownloadManager.Request(u)
                            .setTitle(file)
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "MiMusicaOnline/" + file);
                    getSystemService(DownloadManager.class).enqueue(r);
                    toast("Descargando en Music/MiMusicaOnline");
                } catch (RuntimeException e) {
                    toast("No se pudo iniciar la descarga.");
                }
            });
        }

        @JavascriptInterface
        public void open(String url) {
            Uri u = Uri.parse(url);
            if (!"https".equals(u.getScheme())) return;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (ActivityNotFoundException e) {
                runOnUiThread(() -> toast("No hay un navegador para abrir el enlace."));
            }
        }
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
