package com.mahim.appstore;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.DownloadListener;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://mahim-good.github.io/appstore/";
    private static final String ALLOWED_HOST = "mahim-good.github.io";
    private static final int BG = Color.rgb(246, 249, 251);
    private static final int PANEL = Color.WHITE;
    private static final int ACCENT = Color.rgb(20, 157, 169);
    private static final int INACTIVE = Color.rgb(143, 158, 166);
    private static final int PRIMARY_TEXT = Color.rgb(35, 52, 62);
    private WebView webView;
    private LinearLayout root;
    private LinearLayout content;
    private ImageView appsTab;
    private ImageView downloadsTab;
    private boolean showingDownloads = false;
    private DownloadManager downloadManager;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        buildShell();
        showApps();
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(Color.WHITE);
        nav.setElevation(dp(8));
        appsTab = makeTab(R.drawable.ic_apps, "Apps");
        downloadsTab = makeTab(R.drawable.ic_downloads, "Downloads");
        nav.addView(appsTab, new LinearLayout.LayoutParams(0, dp(60), 1f));
        nav.addView(downloadsTab, new LinearLayout.LayoutParams(0, dp(60), 1f));
        appsTab.setOnClickListener(v -> showApps());
        downloadsTab.setOnClickListener(v -> showDownloads());
        root.addView(nav);
        setContentView(root);
    }

    private ImageView makeTab(int icon, String description) {
        ImageView tab = new ImageView(this);
        tab.setImageResource(icon);
        tab.setContentDescription(description);
        tab.setScaleType(ImageView.ScaleType.CENTER);
        tab.setPadding(dp(12), dp(12), dp(12), dp(12));
        tab.setBackgroundResource(android.R.drawable.list_selector_background);
        return tab;
    }

    private void selectTab(boolean downloads) {
        showingDownloads = downloads;
        appsTab.setColorFilter(downloads ? INACTIVE : ACCENT);
        downloadsTab.setColorFilter(downloads ? ACCENT : INACTIVE);
    }

    private void showApps() {
        selectTab(false);
        content.removeAllViews();
        if (webView == null) {
            webView = new WebView(this);
            webView.setBackgroundColor(Color.WHITE);
            webView.getSettings().setJavaScriptEnabled(true);
            webView.getSettings().setDomStorageEnabled(true);
            webView.getSettings().setAllowFileAccess(false);
            webView.getSettings().setAllowContentAccess(false);
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    Uri uri = request.getUrl();
                    return !("https".equalsIgnoreCase(uri.getScheme())
                            && ALLOWED_HOST.equalsIgnoreCase(uri.getHost()));
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    Uri uri = Uri.parse(url);
                    return !("https".equalsIgnoreCase(uri.getScheme())
                            && ALLOWED_HOST.equalsIgnoreCase(uri.getHost()));
                }
            });
            webView.setDownloadListener((url, userAgent, disposition, mimeType, length) ->
                    startApkDownload(url, disposition));
            webView.loadUrl(HOME);
        }
        if (webView.getParent() != null) ((ViewGroup) webView.getParent()).removeView(webView);
        content.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void startApkDownload(String url, String disposition) {
        try {
            Uri uri = Uri.parse(url);
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (name.isEmpty() || !name.endsWith(".apk")) {
                Toast.makeText(this, "Only .apk files can be downloaded", Toast.LENGTH_LONG).show();
                return;
            }
            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle(name);
            request.setDescription("Downloading APK");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            downloadManager.enqueue(request);
            Toast.makeText(this, "APK download started", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not start download", Toast.LENGTH_LONG).show();
        }
    }

    private void showDownloads() {
        selectTab(true);
        content.removeAllViews();
        TextView heading = new TextView(this);
        heading.setText("Downloads");
        heading.setTextColor(PRIMARY_TEXT);
        heading.setTextSize(22);
        heading.setPadding(dp(20), dp(20), dp(20), dp(12));
        content.addView(heading);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), 0, dp(14), dp(16));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        DownloadManager.Query query = new DownloadManager.Query();
        try (Cursor cursor = downloadManager.query(query)) {
            boolean found = false;
            if (cursor != null) {
                int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
                int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
                int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                                while (cursor.moveToNext()) {
                    String title = cursor.getString(titleCol);
                    if (title == null || !title.toLowerCase(Locale.ROOT).endsWith(".apk")) continue;
                    found = true;
                    long id = cursor.getLong(idCol);
                    int status = cursor.getInt(statusCol);
                    String state = statusText(status);
                    TextView item = new TextView(this);
                    item.setText(title + "\n" + state + "\nTap to install when complete");
                    item.setTextColor(PRIMARY_TEXT);
                    item.setTextSize(14);
                    item.setPadding(dp(16), dp(16), dp(16), dp(16));
                    item.setBackgroundColor(PANEL);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = dp(10);
                    list.addView(item, lp);
                    item.setOnClickListener(v -> openDownloadedApk(id));
                }
            }
            if (!found) addEmptyMessage(list, "No APK downloads yet");
        } catch (Exception e) {
            addEmptyMessage(list, "Could not load downloads");
        }
    }

    private void addEmptyMessage(LinearLayout list, String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(Color.rgb(105, 122, 132));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(20), dp(40), dp(20), dp(40));
        list.addView(empty);
    }

    private String statusText(int status) {
        if (status == DownloadManager.STATUS_SUCCESSFUL) return "Downloaded";
        if (status == DownloadManager.STATUS_FAILED) return "Failed";
        if (status == DownloadManager.STATUS_RUNNING) return "Downloading…";
        if (status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_PAUSED) return "Queued";
        return "In progress";
    }

    private void openDownloadedApk(long id) {
        DownloadManager.Query query = new DownloadManager.Query().setFilterById(id);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()
                    || cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_STATUS))
                    != DownloadManager.STATUS_SUCCESSFUL) {
                Toast.makeText(this, "This APK is not ready yet", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Uri apkUri = downloadManager.getUriForDownloadedFile(id);
        if (apkUri == null) {
            Toast.makeText(this, "APK file is unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open APK installer", Toast.LENGTH_LONG).show();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (showingDownloads) {
            showApps();
        } else if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
