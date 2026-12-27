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
    private static final java.util.Map<Integer, DeviceTestPageActivity> windows = new java.util.HashMap<>();
    private int externalId = -1;
    private android.hardware.display.DisplayManager displays;
    private final android.hardware.display.DisplayManager.DisplayListener listener =
            new android.hardware.display.DisplayManager.DisplayListener() {
                @Override public void onDisplayAdded(int id) {}
                @Override public void onDisplayChanged(int id) {}
                @Override public void onDisplayRemoved(int id) { closeDisplay(id); }
            };

    static boolean showExisting(int id) {
        DeviceTestPageActivity current = windows.get(id);
        if (current == null || current.isFinishing() || current.isDestroyed()) return false;
        try {
            for (android.app.ActivityManager.AppTask task : current.getSystemService(android.app.ActivityManager.class).getAppTasks()) {
                if (task.getTaskInfo().id == current.getTaskId()) {
                    task.moveToFront();
                    break;
                }
            }
        } catch (IllegalArgumentException | SecurityException e) {
            android.util.Log.w("DeX", "Monitor task already closing or unavailable", e);
        }
        return true;
    }

    static void closeAutomatic() {
        for (DeviceTestPageActivity activity : new java.util.ArrayList<>(windows.values())) {
            if (activity.getIntent().getBooleanExtra("automatic", false)) closeDisplay(activity.externalId);
        }
    }

    static void closeDisplay(int id) {
        DeviceTestPageActivity activity = windows.remove(id);
        if (activity != null) {
            if (activity.page != null) {
                activity.page.removeCallbacks(activity.reconnect);
                activity.page.setVisibility(View.GONE);
                activity.page.stopLoading();
            }
            activity.finishAndRemoveTask();
        }
    }

    private boolean validDisplay() {
        return externalId < 0 || (displays.getDisplay(externalId) != null
                && getWindowManager().getDefaultDisplay().getDisplayId() == externalId);
    }

    private WebView page;
    private String host;
    private boolean monitor;
    private boolean paused;
    private Runnable reconnect;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        externalId = getIntent().getIntExtra("displayId", -1);
        if (externalId >= 0) {
            displays = getSystemService(android.hardware.display.DisplayManager.class);
            if (!validDisplay() || (getIntent().getBooleanExtra("automatic", false) && !DexMonitorService.enabled(this))) {
                finishAndRemoveTask();
                return;
            }
            windows.put(externalId, this);
            displays.registerDisplayListener(listener, null);
        }
        try {
            host = DeviceAddress.normalize(externalId >= 0 ? getIntent().getStringExtra("monitorHost") : HomeActivity.serverIp);
        } catch (IllegalArgumentException error) {
            Toast.makeText(this, R.string.msg_connect_first, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        monitor = getIntent().getBooleanExtra("driveMonitor", false);
        String path = monitor ? "/monitor/" : "/tests/";
        String url = "http://" + host + ":5005" + path + (monitor ? "" : "ui");
        if (monitor) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
        if (monitor) bar.setVisibility(View.GONE);
        page = new WebView(this);
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        WebSettings settings = page.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(monitor);
        reconnect = () -> {
            if (monitor && !paused && !isFinishing() && page != null && retry.getVisibility() == View.VISIBLE) {
                retry.performClick();
            }
        };
        retry.setOnClickListener(v -> {
            retry.setVisibility(View.GONE);
            status.setText("C4 연결 중…");
            page.loadUrl(url);
        });
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri target = request.getUrl();
                return !("http".equals(target.getScheme()) && host.equals(target.getHost())
                    && target.getPort() == 5005 && target.getPath() != null && target.getPath().startsWith(path));
            }
            private void showError() {
                bar.setVisibility(View.VISIBLE);
                status.setText("C4 연결을 확인하세요");
                retry.setVisibility(View.VISIBLE);
                if (monitor) {
                    page.removeCallbacks(reconnect);
                    page.postDelayed(reconnect, 3000);
                }
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showError();
            }
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (!request.isForMainFrame()) return;
                if (monitor && response.getStatusCode() == 404) {
                    bar.setVisibility(View.VISIBLE);
                    status.setText("C4 주행 모니터 업데이트 필요");
                    retry.setVisibility(View.VISIBLE);
                    return;
                }
                if (response.getStatusCode() == 404 && url.equals(request.getUrl().toString())
                        && host.equals(HomeActivity.serverIp) && !isFinishing()) {
                    Toast.makeText(DeviceTestPageActivity.this, "C4에 시험 페이지가 없어 기존 화면을 엽니다.", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(DeviceTestPageActivity.this, DeviceTestsActivity.class));
                    finish();
                } else showError();
            }
            @Override public void onPageFinished(WebView view, String address) {
                if (retry.getVisibility() == View.GONE) {
                    status.setText("C4 · " + host);
                    if (monitor) bar.setVisibility(View.GONE);
                }
            }
        });
        page.loadUrl(url);
    }

    @Override protected void onPause() {
        if (!monitor && page != null) page.onPause();
        super.onPause();
    }

    // DeX may pause a visible window while the driver uses the navigation window.
    @Override protected void onStop() {
        if (monitor && page != null) {
            paused = true;
            page.removeCallbacks(reconnect);
            page.evaluateJavascript("window.dispatchEvent(new Event('pagehide'))", null);
            page.onPause();
        }
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!validDisplay()) {
            finishAndRemoveTask();
            return;
        }
        if (page != null) {
            if (!monitor && !host.equals(HomeActivity.serverIp)) finish();
            else {
                page.onResume();
                if (monitor && paused) {
                    paused = false;
                    page.evaluateJavascript("window.dispatchEvent(new Event('pageshow'))", null);
                    page.post(reconnect);
                }
            }
        }
    }

    @Override protected void onDestroy() {
        if (displays != null) {
            displays.unregisterDisplayListener(listener);
            windows.remove(externalId, this);
        }
        if (page != null) {
            ((LinearLayout) page.getParent()).removeView(page);
            page.removeCallbacks(reconnect);
            page.destroy();
            page = null;
        }
        super.onDestroy();
    }
}
