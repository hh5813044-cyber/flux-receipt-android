package com.flux.receipt;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public final class WebLoginActivity extends AppCompatActivity {
    private static final String LOGIN_URL = TmsClient.BASE_URL + "Login";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WebView webView;
    private boolean completed;

    private final Runnable loginProbe = new Runnable() {
        @Override
        public void run() {
            if (completed || webView == null) {
                return;
            }
            webView.evaluateJavascript(
                    "(function(){try{return document.body&&document.body.innerText.indexOf('调度执行')>=0?'YES':'NO';}catch(e){return 'NO';}})()",
                    value -> {
                        if (!completed && value != null && value.contains("YES")) {
                            completeWebLogin();
                        } else {
                            handler.postDelayed(this, 900);
                        }
                    }
            );
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TmsClient.getInstance().clearSession();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setFitsSystemWindows(true);

        TextView header = new TextView(this);
        header.setText("网页登录  ·  登录成功后自动返回");
        header.setTextColor(Color.WHITE);
        header.setTextSize(16);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(14), dp(18), dp(14));
        header.setBackgroundColor(Color.rgb(7, 63, 109));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setUserAgentString(settings.getUserAgentString()
                .replace("; wv", "")
                .replace("Version/4.0 ", ""));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);
        WebView.setWebContentsDebuggingEnabled(false);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                handler.removeCallbacks(loginProbe);
                handler.postDelayed(loginProbe, 700);
            }
        });
        root.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        webView.loadUrl(LOGIN_URL);
    }

    private void completeWebLogin() {
        if (completed) {
            return;
        }
        completed = true;
        CookieManager cookieManager = CookieManager.getInstance();
        String cookies = cookieManager.getCookie(TmsClient.BASE_URL);
        TmsClient.getInstance().importCookieHeader(cookies);
        cookieManager.flush();
        if (!TmsClient.getInstance().isLoggedIn()) {
            completed = false;
            handler.postDelayed(loginProbe, 900);
            return;
        }
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
