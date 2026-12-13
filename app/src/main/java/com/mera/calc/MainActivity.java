package com.mera.calc;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Native WebView shell with an on-screen error panel for troubleshooting. */
public final class MainActivity extends Activity {
    private static final String TAG = "MeraWeb";
    private static final String LOCAL_HOST = "mera.local";
    private static final String START_URL = "https://mera.local/index.html";

    private WebView webView;
    private TextView diagnosticText;
    private ScrollView diagnosticPanel;
    private final StringBuilder diagnosticLog = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Color.rgb(245, 245, 243));
        getWindow().setNavigationBarColor(Color.rgb(245, 245, 243));
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );

        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(245, 245, 243));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    report("JS ERROR: " + message.message() + "\n" +
                        message.sourceId() + ":" + message.lineNumber());
                }
                return true;
            }
        });
        webView.setWebViewClient(new LocalAssetClient());

        root.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        diagnosticText = new TextView(this);
        diagnosticText.setTextColor(Color.rgb(125, 20, 20));
        diagnosticText.setTextSize(12);
        diagnosticText.setTextIsSelectable(true);
        diagnosticText.setPadding(dp(12), dp(10), dp(12), dp(10));
        diagnosticText.setBackgroundColor(Color.rgb(255, 235, 235));

        diagnosticPanel = new ScrollView(this);
        diagnosticPanel.setFillViewport(true);
        diagnosticPanel.addView(diagnosticText);
        diagnosticPanel.setVisibility(View.GONE);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(230), Gravity.TOP
        );
        panelParams.setMargins(dp(8), dp(8), dp(8), 0);
        root.addView(diagnosticPanel, panelParams);

        setContentView(root);
        webView.loadUrl(START_URL);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void report(String message) {
        Log.e(TAG, message);
        runOnUiThread(() -> {
            if (diagnosticText == null || diagnosticPanel == null) return;
            diagnosticLog.append(message).append("\n\n");
            if (diagnosticLog.length() > 7000) {
                diagnosticLog.delete(0, diagnosticLog.length() - 7000);
            }
            diagnosticText.setText(diagnosticLog.toString());
            diagnosticPanel.setVisibility(View.VISIBLE);
        });
    }

    private final class LocalAssetClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return intercept(request.getUrl());
        }

        @SuppressWarnings("deprecation")
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
            return intercept(Uri.parse(url));
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            super.onReceivedError(view, request, error);
            report("LOAD ERROR: " + error.getErrorCode() + " " + error.getDescription() +
                "\nURL: " + request.getUrl());
        }

        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
            super.onReceivedHttpError(view, request, response);
            if (response.getStatusCode() >= 400) {
                report("HTTP ERROR: " + response.getStatusCode() + " " + response.getReasonPhrase() +
                    "\nURL: " + request.getUrl());
            }
        }

        private WebResourceResponse intercept(Uri uri) {
            if (uri == null || !LOCAL_HOST.equalsIgnoreCase(uri.getHost())) {
                return null;
            }

            String path = uri.getPath();
            if (path == null || path.length() == 0 || "/".equals(path)) {
                path = "/index.html";
            }
            if (path.startsWith("/")) path = path.substring(1);
            if (path.contains("..") || path.indexOf('\\') >= 0) {
                report("BLOCKED ASSET PATH: " + path);
                return notFound();
            }

            try {
                InputStream stream = getAssets().open(path);
                Map<String, String> headers = new HashMap<>();
                headers.put("Access-Control-Allow-Origin", "https://" + LOCAL_HOST);
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mimeType(path), "UTF-8", 200, "OK", headers, stream);
            } catch (IOException error) {
                report("ASSET NOT FOUND: " + path + "\n" + error);
                return notFound();
            }
        }

        private WebResourceResponse notFound() {
            return new WebResourceResponse(
                "text/plain", "UTF-8", 404, "Not Found",
                Collections.<String, String>emptyMap(),
                new ByteArrayInputStream(new byte[0])
            );
        }
    }

    private static String mimeType(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webmanifest")) return "application/manifest+json";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        return "application/octet-stream";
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
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
