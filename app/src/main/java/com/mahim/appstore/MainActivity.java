package com.mahim.appstore;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.DownloadListener;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.webkit.WebResourceError;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Switch;
import android.widget.Toast;
import android.util.Log;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://mahim-good.github.io/appstore/";
    private static final String ALLOWED_HOST = "mahim-good.github.io";
    private static final int ACCENT = Color.rgb(20, 157, 169);
    private boolean darkMode;
    private int backgroundColor() { return darkMode ? Color.rgb(18, 23, 29) : Color.rgb(246, 249, 251); }
    private int panelColor() { return darkMode ? Color.rgb(30, 37, 45) : Color.WHITE; }
    private int primaryTextColor() { return darkMode ? Color.rgb(238, 243, 247) : Color.rgb(35, 52, 62); }
    private int mutedColor() { return darkMode ? Color.rgb(166, 180, 192) : Color.rgb(125, 143, 153); }

    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private SwipeRefreshLayout downloadsSwipeRefresh;
    private LinearLayout content;
    private ImageView appsTab;
    private ImageView downloadsTab;
    private ImageView settingsTab;
    private boolean showingDownloads;
    private boolean showingSettings;
    private DownloadManager downloadManager;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        darkMode = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("dark_mode", false);
        buildShell();
        showApps();
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(backgroundColor());

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(panelColor());
        nav.setElevation(dp(8));

        appsTab = makeTab(R.drawable.ic_apps, "Apps");
        downloadsTab = makeTab(R.drawable.ic_downloads, "Downloads");
        settingsTab = makeTab(R.drawable.ic_settings_gear, "Settings");
        nav.addView(appsTab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        nav.addView(downloadsTab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        nav.addView(settingsTab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        appsTab.setOnClickListener(v -> showApps());
        downloadsTab.setOnClickListener(v -> showDownloads());
        settingsTab.setOnClickListener(v -> showSettings());
        root.addView(nav);
        setContentView(root);
    }

    private ImageView makeTab(int icon, String description) {
        ImageView tab = new ImageView(this);
        tab.setImageResource(icon);
        tab.setContentDescription(description);
        tab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        tab.setPadding(dp(16), dp(14), dp(16), dp(14));
        tab.setImageTintList(ColorStateList.valueOf(mutedColor()));
        tab.setBackgroundResource(android.R.drawable.list_selector_background);
        return tab;
    }

    private void selectTab(int selected) {
        showingDownloads = selected == 1;
        showingSettings = selected == 2;
        appsTab.setImageTintList(ColorStateList.valueOf(selected == 0 ? ACCENT : mutedColor()));
        downloadsTab.setImageTintList(ColorStateList.valueOf(selected == 1 ? ACCENT : mutedColor()));
        settingsTab.setImageTintList(ColorStateList.valueOf(selected == 2 ? ACCENT : mutedColor()));
    }

    private void applyWebViewTheme() {
        if (webView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        webView.getSettings().setForceDark(darkMode ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
    }

    private void showApps() {
        selectTab(0);
        content.removeAllViews();
        if (webView == null) {
            webView = new WebView(this);
            webView.setBackgroundColor(backgroundColor());
            webView.getSettings().setJavaScriptEnabled(true);
            webView.getSettings().setDomStorageEnabled(true);
            webView.getSettings().setAllowFileAccess(false);
            webView.getSettings().setAllowContentAccess(false);
            applyWebViewTheme();
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageFinished(WebView view, String url) {
                    if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    if (request.isForMainFrame() && swipeRefresh != null) swipeRefresh.setRefreshing(false);
                }

                @Override
                public void onReceivedHttpError(WebView view, WebResourceRequest request, android.webkit.WebResourceResponse response) {
                    if (request.isForMainFrame() && swipeRefresh != null) swipeRefresh.setRefreshing(false);
                }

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
                    startApkDownload(url, disposition, mimeType, userAgent));
            webView.loadUrl(HOME);
        }
        if (swipeRefresh == null) {
            swipeRefresh = new SwipeRefreshLayout(this);
            swipeRefresh.setColorSchemeColors(ACCENT);
            swipeRefresh.setOnChildScrollUpCallback((parent, child) -> webView != null && webView.canScrollVertically(-1));
            swipeRefresh.setOnRefreshListener(() -> {
                if (webView != null) webView.reload();
                else swipeRefresh.setRefreshing(false);
            });
        }
        if (webView.getParent() != null) {
            ((ViewGroup) webView.getParent()).removeView(webView);
        }
        if (swipeRefresh.getParent() != null) {
            ((ViewGroup) swipeRefresh.getParent()).removeView(swipeRefresh);
        }
        swipeRefresh.removeAllViews();
        swipeRefresh.addView(webView, new SwipeRefreshLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(swipeRefresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private boolean handleNavigation(Uri uri) {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return true;
        if (ALLOWED_HOST.equalsIgnoreCase(uri.getHost())) return false;
        String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
        String fullUrl = uri.toString().toLowerCase(Locale.ROOT);
        String decodedPath = path;
        try { decodedPath = Uri.decode(path).toLowerCase(Locale.ROOT); } catch (Exception ignored) { }
        boolean apkLink = decodedPath.endsWith(".apk") || fullUrl.contains(".apk?") ||
                fullUrl.contains(".apk&") || fullUrl.endsWith(".apk");
        if (apkLink) {
            startApkDownload(uri.toString(), "", "application/vnd.android.package-archive",
                    webView == null ? "" : webView.getSettings().getUserAgentString());
            return true;
        }
        // Let HTTPS download hosts respond normally. WebView's DownloadListener below
        // catches attachment responses even when the URL itself has no .apk suffix.
        return false;
    }

    private void startApkDownload(String url, String disposition, String mimeType, String userAgent) {
        try {
            if (downloadManager == null) {
                Toast.makeText(this, "Android Download Manager is unavailable", Toast.LENGTH_LONG).show();
                return;
            }
            Uri uri = Uri.parse(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())) {
                Toast.makeText(this, "For safety, only HTTPS downloads are allowed", Toast.LENGTH_LONG).show();
                return;
            }
            String name = filenameFromDisposition(disposition);
            if (name.isEmpty()) name = URLUtil.guessFileName(url, disposition, mimeType);
            if (name == null || name.trim().isEmpty()) name = "app-" + System.currentTimeMillis() + ".apk";
            name = URLDecoder.decode(name, StandardCharsets.UTF_8.name()).replaceAll("[^A-Za-z0-9._-]", "_");
            if (!name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                name = name.replaceAll("\\.[A-Za-z0-9]{1,8}$", "") + ".apk";
            }
            java.io.File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (new java.io.File(downloads, name).exists()) {
                int dot = name.toLowerCase(Locale.ROOT).lastIndexOf(".apk");
                name = name.substring(0, dot) + "-" + System.currentTimeMillis() + ".apk";
            }
            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle(name);
            request.setDescription("Mahim App Store - APK download");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) request.addRequestHeader("Cookie", cookies);
            if (userAgent != null && !userAgent.isEmpty()) request.addRequestHeader("User-Agent", userAgent);
            String referer = webView == null ? null : webView.getUrl();
            if (referer != null && !referer.isEmpty()) request.addRequestHeader("Referer", referer);
            long downloadId = downloadManager.enqueue(request);
            if (downloadId <= 0) {
                Toast.makeText(this, "Android could not queue this download", Toast.LENGTH_LONG).show();
                return;
            }
            getSharedPreferences("downloads", MODE_PRIVATE).edit()
                    .putLong("last_download_id", downloadId).apply();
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
        selectTab(1);
        content.removeAllViews();

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(14), dp(16), dp(8));
        TextView heading = new TextView(this);
        heading.setText("Downloads");
        heading.setTextColor(primaryTextColor());
        heading.setTextSize(22);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        header.addView(heading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView refresh = new TextView(this);
        refresh.setText("↻");
        refresh.setTextSize(28);
        refresh.setTextColor(ACCENT);
        refresh.setGravity(Gravity.CENTER);
        refresh.setContentDescription("Refresh downloads");
        refresh.setClickable(true);
        refresh.setFocusable(true);
        header.addView(refresh, new LinearLayout.LayoutParams(dp(48), dp(48)));
        content.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(16));
        scroll.addView(list);

        downloadsSwipeRefresh = new SwipeRefreshLayout(this);
        downloadsSwipeRefresh.setColorSchemeColors(ACCENT);
        downloadsSwipeRefresh.setOnRefreshListener(() -> refreshDownloadsContent(list));
        downloadsSwipeRefresh.addView(scroll, new SwipeRefreshLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(downloadsSwipeRefresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        refresh.setOnClickListener(v -> {
            if (downloadsSwipeRefresh != null) downloadsSwipeRefresh.setRefreshing(true);
            refreshDownloadsContent(list);
        });

        refreshDownloadsContent(list);
    }

    private void refreshDownloadsContent(LinearLayout list) {
        list.removeAllViews();
        boolean found = false;
        try {
            if (downloadManager == null) {
                downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            }
            if (downloadManager == null) {
                addEmptyMessage(list, "Android Download Manager is unavailable.");
                return;
            }

            DownloadManager.Query query = new DownloadManager.Query();
            try (Cursor cursor = downloadManager.query(query)) {
                if (cursor == null) {
                    addEmptyMessage(list, "Android did not return the download list. Tap refresh to try again.");
                    return;
                }

                int idCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID);
                int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
                int statusCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS);
                int reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    int status = cursor.getInt(statusCol);
                    String title = titleCol >= 0 ? cursor.getString(titleCol) : null;
                    if (title == null || title.trim().isEmpty()) title = "Download";

                    String state = statusText(status);
                    if (status == DownloadManager.STATUS_FAILED && reasonCol >= 0) {
                        state += " (error " + cursor.getInt(reasonCol) + ")";
                    }

                    LinearLayout item = new LinearLayout(this);
                    item.setOrientation(LinearLayout.HORIZONTAL);
                    item.setGravity(Gravity.CENTER_VERTICAL);
                    item.setPadding(dp(12), dp(12), dp(10), dp(12));
                    item.setBackgroundColor(panelColor());

                    ImageView appIcon = new ImageView(this);
                    appIcon.setImageResource(android.R.drawable.sym_def_app_icon);
                    appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    String localUri = null;
                    int localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                    if (localUriCol >= 0 && !cursor.isNull(localUriCol)) localUri = cursor.getString(localUriCol);
                    if (status == DownloadManager.STATUS_SUCCESSFUL && localUri != null) {
                        try {
                            Uri downloadedUri = Uri.parse(localUri);
                            String apkPath = downloadedUri.getPath();
                            if ("file".equalsIgnoreCase(downloadedUri.getScheme()) && apkPath != null) {
                                android.content.pm.PackageInfo apkInfo = getPackageManager().getPackageArchiveInfo(apkPath, 0);
                                if (apkInfo != null && apkInfo.applicationInfo != null) {
                                    apkInfo.applicationInfo.sourceDir = apkPath;
                                    apkInfo.applicationInfo.publicSourceDir = apkPath;
                                    android.graphics.drawable.Drawable downloadedIcon = apkInfo.applicationInfo.loadIcon(getPackageManager());
                                    if (downloadedIcon != null) appIcon.setImageDrawable(downloadedIcon);
                                }
                            }
                        } catch (Exception iconError) {
                            Log.w("MahimAppStore", "Could not load downloaded APK icon", iconError);
                        }
                    }
                    item.addView(appIcon, new LinearLayout.LayoutParams(dp(48), dp(48)));

                    LinearLayout details = new LinearLayout(this);
                    details.setOrientation(LinearLayout.VERTICAL);
                    details.setPadding(dp(12), 0, dp(8), 0);

                    TextView name = new TextView(this);
                    name.setText(title);
                    name.setTextColor(primaryTextColor());
                    name.setTextSize(14);
                    name.setTypeface(null, android.graphics.Typeface.BOLD);

                    TextView info = new TextView(this);
                    info.setText("File download • " + state);
                    info.setTextColor(mutedColor());
                    info.setTextSize(12);
                    details.addView(name);
                    details.addView(info);
                    item.addView(details, new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    ImageView delete = new ImageView(this);
                    delete.setImageResource(R.drawable.ic_delete);
                    delete.setImageTintList(ColorStateList.valueOf(Color.rgb(205, 63, 75)));
                    delete.setBackgroundResource(R.drawable.bg_delete_button);
                    delete.setScaleType(ImageView.ScaleType.CENTER);
                    delete.setPadding(dp(11), dp(11), dp(11), dp(11));
                    delete.setContentDescription("Delete " + title);
                    delete.setClickable(true);
                    delete.setFocusable(true);
                    item.addView(delete, new LinearLayout.LayoutParams(dp(44), dp(44)));

                    final long downloadId = id;
                    final int downloadStatus = status;
                    delete.setOnClickListener(v -> {
                        try {
                            downloadManager.remove(downloadId);
                            refreshDownloadsContent(list);
                            Toast.makeText(this, "Download deleted", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Log.e("MahimAppStore", "Could not delete download", e);
                            Toast.makeText(this, "Could not delete this download", Toast.LENGTH_LONG).show();
                        }
                    });

                    LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    itemLp.bottomMargin = dp(10);
                    list.addView(item, itemLp);
                    item.setOnClickListener(v -> openDownloadedApk(downloadId, downloadStatus));
                    found = true;
                }
            }

            if (!found) addEmptyMessage(list, "No downloads yet");
        } catch (Exception e) {
            Log.e("MahimAppStore", "Could not query DownloadManager", e);
            addEmptyMessage(list, "Could not read downloads: " +
                    (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        } finally {
            if (downloadsSwipeRefresh != null) downloadsSwipeRefresh.setRefreshing(false);
        }
    }

    private void showSettings() {
        selectTab(2);
        content.removeAllViews();

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(22), dp(20), dp(24));
        scroll.addView(page);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView heading = new TextView(this);
        heading.setText("Settings");
        heading.setTextColor(primaryTextColor());
        heading.setTextSize(24);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        page.addView(heading);

        TextView subtitle = new TextView(this);
        subtitle.setText("Manage your Mahim App Store experience");
        subtitle.setTextColor(mutedColor());
        subtitle.setTextSize(14);
        LinearLayout.LayoutParams subtitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleLp.bottomMargin = dp(22);
        page.addView(subtitle, subtitleLp);

        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        themeRow.setPadding(dp(16), dp(12), dp(12), dp(12));
        themeRow.setBackgroundColor(panelColor());
        LinearLayout themeText = new LinearLayout(this);
        themeText.setOrientation(LinearLayout.VERTICAL);
        TextView themeTitle = new TextView(this);
        themeTitle.setText("Dark mode");
        themeTitle.setTextColor(primaryTextColor());
        themeTitle.setTextSize(15);
        themeTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView themeDescription = new TextView(this);
        themeDescription.setText("Use a dark appearance");
        themeDescription.setTextColor(mutedColor());
        themeDescription.setTextSize(13);
        themeText.addView(themeTitle);
        themeText.addView(themeDescription);
        themeRow.addView(themeText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch darkSwitch = new Switch(this);
        darkSwitch.setChecked(darkMode);
        darkSwitch.setContentDescription("Dark mode");
        themeRow.addView(darkSwitch);
        LinearLayout.LayoutParams themeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        themeLp.bottomMargin = dp(10);
        page.addView(themeRow, themeLp);
        darkSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (darkMode == checked) return;
            darkMode = checked;
            getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("dark_mode", checked).apply();
            applyWebViewTheme();
            boolean wasDownloads = showingDownloads;
            boolean wasSettings = showingSettings;
            buildShell();
            if (wasDownloads) showDownloads();
            else if (wasSettings) showSettings();
            else showApps();
        });

        addSettingsRow(page, "App downloads", "Downloaded APKs are saved in your public Downloads folder.");
        addSettingsRow(page, "Supported downloads", "APK files are downloaded over secure HTTPS connections.");
        addSettingsRow(page, "App information", "Mahim App Store");
        addSettingsRow(page, "Version", "1.0");

        TextView reload = new TextView(this);
        reload.setText("Reload app store");
        reload.setTextColor(Color.WHITE);
        reload.setTextSize(14);
        reload.setTypeface(null, android.graphics.Typeface.BOLD);
        reload.setGravity(Gravity.CENTER);
        reload.setPadding(dp(18), dp(14), dp(18), dp(14));
        reload.setBackgroundResource(android.R.drawable.btn_default);
        reload.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        LinearLayout.LayoutParams reloadLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        reloadLp.topMargin = dp(18);
        page.addView(reload, reloadLp);
        reload.setOnClickListener(v -> showApps());
    }

    private void addSettingsRow(LinearLayout page, String title, String detail) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundColor(panelColor());
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextColor(primaryTextColor());
        label.setTextSize(15);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView value = new TextView(this);
        value.setText(detail);
        value.setTextColor(mutedColor());
        value.setTextSize(13);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.topMargin = dp(5);
        card.addView(label);
        card.addView(value, valueLp);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        page.addView(card, cardLp);
    }

    private void addEmptyMessage(LinearLayout list, String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(mutedColor());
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
    protected void onResume() {
        super.onResume();
        if (showingDownloads && content != null) showDownloads();
    }

    @Override
    public void onBackPressed() {
        if (showingDownloads || showingSettings) showApps();
        else if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}