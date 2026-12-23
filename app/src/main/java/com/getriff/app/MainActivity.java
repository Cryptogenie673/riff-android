package com.getriff.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String HOME = "https://getriff.v6.rocks/";
    private WebView web;
    private LinearLayout error;
    private String pendingPost;
    private boolean pageReady;
    private boolean pageFailed;

    private boolean isRiff(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme())
                && "getriff.v6.rocks".equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.rgb(11,16,14));
        getWindow().setNavigationBarColor(Color.rgb(11,16,14));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(11,16,14));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(11,16,14));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setBuiltInZoomControls(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return r.isForMainFrame() && route(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return route(Uri.parse(url)); }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap favicon) {
                pageReady = false;
                pageFailed = false;
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (isRiff(Uri.parse(url)) && !pageFailed) {
                    error.setVisibility(View.GONE);
                    pageReady = true;
                    injectSharedPost();
                }
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest request, WebResourceError failure) {
                if (request.isForMainFrame()) showError();
            }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 400) showError();
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));
        error = new LinearLayout(this);
        error.setGravity(Gravity.CENTER);
        error.setOrientation(LinearLayout.VERTICAL);
        error.setPadding(dp(28),dp(28),dp(28),dp(28));
        error.setBackgroundColor(Color.rgb(11,16,14));
        TextView message = new TextView(this);
        message.setText("Riff couldn’t connect.\nCheck your internet and try again.");
        message.setTextColor(Color.WHITE);
        message.setTextSize(18);
        message.setGravity(Gravity.CENTER);
        error.addView(message, new LinearLayout.LayoutParams(-1,-2));
        Button retry = new Button(this);
        retry.setText("Try again");
        retry.setOnClickListener(v -> { error.setVisibility(View.GONE); web.loadUrl(HOME); });
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2,-2);
        buttonParams.topMargin = dp(20);
        error.addView(retry,buttonParams);
        error.setVisibility(View.GONE);
        root.addView(error,new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        readShare(getIntent());
        if (saved == null || web.restoreState(saved) == null) web.loadUrl(HOME);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private boolean route(Uri uri) {
        if (isRiff(uri)) return false;
        if ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) {
            try { startActivity(new Intent(Intent.ACTION_VIEW,uri)); }
            catch (ActivityNotFoundException ex) { Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show(); }
        }
        return true;
    }
    private void showError() {
        pageFailed=true; pageReady=false; error.setVisibility(View.VISIBLE);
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
        if (!pageReady || pendingPost == null || web.getUrl() == null || !isRiff(Uri.parse(web.getUrl()))) return;
        String text = pendingPost;
        pendingPost = null;
        web.evaluateJavascript("(function(){var p=document.getElementById('post');if(p){p.value="
            + JSONObject.quote(text) + ";p.dispatchEvent(new Event('input',{bubbles:true}));p.focus();}})()",null);
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); readShare(intent); }
    @Override protected void onSaveInstanceState(Bundle out) { web.saveState(out); super.onSaveInstanceState(out); }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { if(web!=null) { web.stopLoading(); web.destroy(); } super.onDestroy(); }
}
