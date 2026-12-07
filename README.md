# Mahim App Store

A small Android app with a fixed app-store homepage at https://mahim-good.github.io/appstore/.

## Features
- Only two tabs: Apps and Downloads.
- No address bar or custom URL entry.
- The Apps tab always opens the fixed homepage.
- Only links whose filename ends in `.apk` are accepted by the download handler.
- Downloads are listed in the app; tapping a completed APK opens Android's package installer.

## Build
GitHub Actions builds a debug APK on pushes to `main` and on manual workflow runs. Download it from the workflow run's Artifacts section.

Android still asks the user to confirm installation and may require enabling permission to install unknown apps for this app.


The first GitHub Actions build is triggered automatically by repository updates.
