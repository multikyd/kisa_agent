package com.kisapilot.kisaagent;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class DeviceTestPageActivity extends AppCompatActivity {
    private WebView page;
    private String host;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            host = DeviceAddress.normalize(HomeActivity.serverIp);
        } catch (IllegalArgumentException error) {
            Toast.makeText(this, R.string.msg_connect_first, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        String url = "http://" + host + ":5005/tests/ui";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        Button back = new Button(this);
        back.setText("‹ 돌아가기");
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView status = new TextView(this);
        status.setText("C4 연결 중…");
        bar.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        Button retry = new Button(this);
        retry.setText("재연결");
        retry.setVisibility(View.GONE);
        bar.addView(retry);
        root.addView(bar);
        page = new WebView(this);
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        WebSettings settings = page.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setJavaScriptEnabled(true);
        retry.setOnClickListener(v -> {
            retry.setVisibility(View.GONE);
            status.setText("C4 연결 중…");
            page.loadUrl(url);
        });
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri target = request.getUrl();
                return !("http".equals(target.getScheme()) && host.equals(target.getHost())
                    && target.getPort() == 5005 && target.getPath() != null && target.getPath().startsWith("/tests/"));
            }
            private void showError() {
                status.setText("C4 연결을 확인하세요");
                retry.setVisibility(View.VISIBLE);
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showError();
            }
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (!request.isForMainFrame()) return;
                if (response.getStatusCode() == 404 && url.equals(request.getUrl().toString())
                        && host.equals(HomeActivity.serverIp) && !isFinishing()) {
                    Toast.makeText(DeviceTestPageActivity.this, "C4에 시험 페이지가 없어 기존 화면을 엽니다.", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(DeviceTestPageActivity.this, DeviceTestsActivity.class));
                    finish();
                } else showError();
            }
            @Override public void onPageFinished(WebView view, String address) {
                if (retry.getVisibility() == View.GONE) status.setText("C4 · " + host);
            }
        });
        page.loadUrl(url);
    }

    @Override protected void onPause() {
        if (page != null) {
            page.evaluateJavascript("window.dispatchEvent(new Event('pagehide'))", null);
            page.onPause();
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (page != null) {
            if (!host.equals(HomeActivity.serverIp)) finish();
            else page.onResume();
        }
    }

    @Override protected void onDestroy() {
        if (page != null) {
            ((LinearLayout) page.getParent()).removeView(page);
            page.destroy();
        }
        super.onDestroy();
    }
}
