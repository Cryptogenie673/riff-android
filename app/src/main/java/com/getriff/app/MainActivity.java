package com.getriff.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

public final class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/index.html";
    private static final String[] ORIGINS = {
        "https://riff.muhammed-gar-1117.chatgpt.site",
        "https://getriff.v6.rocks"
    };
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private WebView web;
    private String pendingPost;
    private boolean pageReady;
    private volatile boolean destroyed;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.rgb(11,16,14));
        getWindow().setNavigationBarColor(Color.rgb(11,16,14));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(11,16,14));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        // Android asset files remain readable even with filesystem access disabled.
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setBuiltInZoomControls(false);
        settings.setBlockNetworkLoads(true);
        web.addJavascriptInterface(new Bridge(),"RiffAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                return req.isForMainFrame() && route(req.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return route(Uri.parse(url));
            }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap favicon) {
                pageReady = false;
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (HOME.equals(url)) { pageReady = true; injectSharedPost(); }
            }
        });
        setContentView(web);
        readShare(getIntent());
        web.loadUrl(HOME);
    }

    private boolean route(Uri uri) {
        if (HOME.equals(uri.toString())) return false;
        if ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) {
            try { startActivity(new Intent(Intent.ACTION_VIEW,uri)); }
            catch (ActivityNotFoundException ex) { Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show(); }
        }
        return true;
    }

    public final class Bridge {
        @JavascriptInterface public void generate(String id, String data) {
            if (destroyed || id == null || !id.matches("[a-zA-Z0-9_]{1,80}")) return;
            if (data == null || data.length() > 30000) {
                deliver(id,error("Post is too large."));
                return;
            }
            executor.execute(() -> deliver(id,request(data)));
        }
        @JavascriptInterface public void copyText(String text) {
            if (text == null || text.length() > 30000) return;
            runOnUiThread(() -> {
                ClipboardManager clipboard = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("Riff",text));
            });
        }
        @JavascriptInterface public String pasteText() {
            ClipboardManager clipboard = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null || !clipboard.hasPrimaryClip()) return "";
            ClipData clip = clipboard.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return "";
            CharSequence text = clip.getItemAt(0).getText();
            return text == null ? "" : text.toString();
        }
    }

    private static String error(String message) {
        try { return new JSONObject().put("error",message).toString(); }
        catch (Exception ex) { return "{\"error\":\"Could not connect to Riff.\"}"; }
    }
    private String request(String data) {
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
        for (String origin : ORIGINS) {
            HttpsURLConnection conn = null;
            boolean requestStarted = false;
            try {
                conn = (HttpsURLConnection)new URL(origin + "/api/generate").openConnection();
                conn.setRequestMethod("POST");
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(7000);
                conn.setReadTimeout(34000);
                conn.setRequestProperty("Origin",origin);
                conn.setRequestProperty("Content-Type","application/json");
                conn.setRequestProperty("Accept","application/json");
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(bytes.length);
                conn.connect();
                // Once sending starts, avoid retrying on ambiguous transport errors.
                requestStarted = true;
                try (OutputStream os = conn.getOutputStream()) { os.write(bytes); }
                int status = conn.getResponseCode();
                String contentType = conn.getContentType();
                boolean json = contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).contains("application/json");
                if (!json && (status == 403 || status == 404 || status == 421)) continue;
                if (!json) return error("Riff's server returned an unexpected response. Try again.");
                InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (stream == null) return error("Riff did not return a response.");
                try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[4096];
                    int n;
                    while((n=in.read(buffer))!=-1) {
                        if(out.size()+n>65536) return error("Riff returned too much data.");
                        out.write(buffer,0,n);
                    }
                    String result = new String(out.toByteArray(),StandardCharsets.UTF_8);
                    return new JSONObject(result).toString();
                }
            } catch (Exception ex) {
                if (requestStarted) return error("Couldn’t finish connecting to Riff. Try again.");
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return error("Couldn’t connect to Riff’s server. Check your connection and try again.");
    }
    private void deliver(String id,String payload) {
        if (destroyed) return;
        runOnUiThread(() -> {
            if (destroyed || web == null || !HOME.equals(web.getUrl())) return;
            web.evaluateJavascript("(function(){var f=window.__riffPending&&window.__riffPending["
                + JSONObject.quote(id) + "];if(f)f(JSON.parse(" + JSONObject.quote(payload) + "));})()",null);
        });
    }
    private void readShare(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        CharSequence shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (shared == null) return;
        String text = shared.toString();
        pendingPost = text.length() > 12000 ? text.substring(0,12000) : text;
        injectSharedPost();
    }
    private void injectSharedPost() {
        if (!pageReady || pendingPost == null || !HOME.equals(web.getUrl())) return;
        String text = pendingPost;
        pendingPost = null;
        web.evaluateJavascript("(function(){var p=document.getElementById('post');if(p){p.value="
            + JSONObject.quote(text) + ";p.dispatchEvent(new Event('input',{bubbles:true}));p.focus();}})()",null);
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent);setIntent(intent);readShare(intent); }
    @Override public void onBackPressed() { if(web.canGoBack())web.goBack();else super.onBackPressed(); }
    @Override protected void onDestroy() {
        destroyed=true; executor.shutdownNow();
        if(web!=null){web.removeJavascriptInterface("RiffAndroid");web.stopLoading();web.destroy();}
        super.onDestroy();
    }
}
