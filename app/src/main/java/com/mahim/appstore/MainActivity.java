package com.mahim.appstore;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.res.ColorStateList;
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

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://mahim-good.github.io/appstore/";
    private static final String ALLOWED_HOST = "mahim-good.github.io";
    private static final int BG = Color.rgb(246, 249, 251);
    private static final int PANEL = Color.WHITE;
    private static final int ACCENT = Color.rgb(20, 157, 169);
    private static final int INACTIVE = Color.rgb(125, 143, 153);
    private static final int PRIMARY_TEXT = Color.rgb(35, 52, 62);

    private WebView webView;
    private LinearLayout content;
    private ImageView appsTab;
    private ImageView downloadsTab;
    private boolean showingDownloads;
    private DownloadManager downloadManager;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        buildShell();
        showApps();
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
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
        nav.addView(appsTab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        nav.addView(downloadsTab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        appsTab.setOnClickListener(v -> showApps());
        downloadsTab.setOnClickListener(v -> showDownloads());
        root.addView(nav);
        setContentView(root);
    }

    private ImageView makeTab(int icon, String description) {
        ImageView tab = new ImageView(this);
        tab.setImageResource(icon);
        tab.setContentDescription(description);
        tab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        tab.setPadding(dp(16), dp(14), dp(16), dp(14));
        tab.setImageTintList(ColorStateList.valueOf(INACTIVE));
        tab.setBackgroundResource(android.R.drawable.list_selector_background);
        return tab;
    }

    private void selectTab(boolean downloads) {
        showingDownloads = downloads;
        appsTab.setImageTintList(ColorStateList.valueOf(downloads ? INACTIVE : ACCENT));
        downloadsTab.setImageTintList(ColorStateList.valueOf(downloads ? ACCENT : INACTIVE));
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
                    return handleNavigation(request.getUrl());
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    return handleNavigation(Uri.parse(url));
                }
            });
            webView.setDownloadListener((url, userAgent, disposition, mimeType, length) ->
                    startApkDownload(url, disposition, mimeType));
            webView.loadUrl(HOME);
        }
        if (webView.getParent() != null) {
            ((ViewGroup) webView.getParent()).removeView(webView);
        }
        content.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private boolean handleNavigation(Uri uri) {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return true;
        if (ALLOWED_HOST.equalsIgnoreCase(uri.getHost())) return false;
        String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
        if (path.endsWith(".apk")) {
            startApkDownload(uri.toString(), "", "application/vnd.android.package-archive");
        } else {
            Toast.makeText(this, "External pages are not opened in this app", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void startApkDownload(String url, String disposition, String mimeType) {
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())) {
                Toast.makeText(this, "For safety, only HTTPS downloads are allowed", Toast.LENGTH_LONG).show();
                return;
            }
            String name = filenameFromDisposition(disposition);
            if (name.isEmpty()) {
                String path = uri.getPath() == null ? "" : uri.getPath();
                name = path.substring(path.lastIndexOf('/') + 1);
            }
            if (name.contains("?")) name = name.substring(0, name.indexOf('?'));
            name = URLDecoder.decode(name, StandardCharsets.UTF_8.name()).replaceAll("[^A-Za-z0-9._-]", "_");
            if (name.isEmpty() || !name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                if (mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("android.package-archive")) {
                    name = "app-" + System.currentTimeMillis() + ".apk";
                } else {
                    Toast.makeText(this, "This link is not an APK download", Toast.LENGTH_LONG).show();
                    return;
                }
            }

            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle(name);
            request.setDescription("Mahim App Store • APK download");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            long id = downloadManager.enqueue(request);
            Toast.makeText(this, "Download started: " + name, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Download could not start: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String filenameFromDisposition(String disposition) {
        if (disposition == null) return "";
        String lower = disposition.toLowerCase(Locale.ROOT);
        int index = lower.indexOf("filename=");
        if (index < 0) index = lower.indexOf("filename*=");
        if (index < 0) return "";
        String value = disposition.substring(index);
        int equals = value.indexOf('=');
        value = value.substring(equals + 1).trim().replace("\"", "");
        if (value.startsWith("UTF-8''")) value = value.substring(7);
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) value = value.substring(0, semicolon);
        return value.trim();
    }

    private void showDownloads() {
        selectTab(true);
        content.removeAllViews();

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(14), dp(16), dp(8));
        TextView heading = new TextView(this);
        heading.setText("Downloads");
        heading.setTextColor(PRIMARY_TEXT);
        heading.setTextSize(22);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        header.addView(heading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = new TextView(this);
        refresh.setText("↻");
        refresh.setTextSize(28);
        refresh.setTextColor(ACCENT);
        refresh.setGravity(Gravity.CENTER);
        refresh.setContentDescription("Refresh downloads");
        refresh.setOnClickListener(v -> showDownloads());
        header.addView(refresh, new LinearLayout.LayoutParams(dp(44), dp(44)));
        content.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(16));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        DownloadManager.Query query = new DownloadManager.Query();
        boolean found = false;
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
                int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
                int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                int localCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                int reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                while (cursor.moveToNext()) {
                    String title = titleCol >= 0 ? cursor.getString(titleCol) : "APK download";
                    String local = localCol >= 0 ? cursor.getString(localCol) : "";
                    boolean apk = (title != null && title.toLowerCase(Locale.ROOT).endsWith(".apk"))
                            || (local != null && local.toLowerCase(Locale.ROOT).contains(".apk"));
                    if (!apk) continue;
                    found = true;
                    long id = cursor.getLong(idCol);
                    int status = cursor.getInt(statusCol);
                    String state = statusText(status);
                    if (status == DownloadManager.STATUS_FAILED && reasonCol >= 0) {
                        state += " (error " + cursor.getInt(reasonCol) + ")";
                    }
                    TextView item = new TextView(this);
                    item.setText("↓   " + title + "\n      " + state
                            + (status == DownloadManager.STATUS_SUCCESSFUL ? "\n      Tap to install" : ""));
                    item.setTextColor(PRIMARY_TEXT);
                    item.setTextSize(14);
                    item.setPadding(dp(16), dp(16), dp(16), dp(16));
                    item.setBackgroundColor(PANEL);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = dp(10);
                    list.addView(item, lp);
                    item.setOnClickListener(v -> openDownloadedApk(id, status));
                }
            }
        } catch (Exception e) {
            addEmptyMessage(list, "Could not load downloads. Please refresh.");
        }
        if (!found) addEmptyMessage(list, "No APK downloads yet");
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
        if (status == DownloadManager.STATUS_FAILED) return "Download failed";
        if (status == DownloadManager.STATUS_RUNNING) return "Downloading…";
        if (status == DownloadManager.STATUS_PENDING) return "Waiting to start…";
        if (status == DownloadManager.STATUS_PAUSED) return "Paused";
        return "In progress";
    }

    private void openDownloadedApk(long id, int status) {
        if (status != DownloadManager.STATUS_SUCCESSFUL) {
            Toast.makeText(this, status == DownloadManager.STATUS_FAILED
                    ? "Download failed. Try downloading again." : "APK is still downloading", Toast.LENGTH_SHORT).show();
            return;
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
        if (showingDownloads) showApps();
        else if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}