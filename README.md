# Training Timer

給格鬥與體能訓練使用的 Android 回合／組間休息計時器：自動循環訓練和休息、英文語音提示、背景執行、浮動小視窗、訓練紀錄統計、PB 紀錄，以及計步器與桌面小工具。

## 下載
- **正式版**：[Releases](https://github.com/pug3468-cloud/round-timer/releases/latest)，下載 `training-timer.apk`
- **測試版**：Releases 中的「測試版」pre-release（每次推送到 `main` 都會自動更新）

用 Android 手機下載後開啟安裝。第一次安裝時，請允許安裝這個來源的 App。

## 文件
- [產品開發紀錄](docs/DEVLOG.md)
- [更新紀錄](CHANGELOG.md)

## 開發
- Kotlin + Jetpack Compose，minSdk 26
- 推送到 `main`：GitHub Actions 跑單元測試、打包簽章 APK，並更新測試版
- 發布正式版：手動執行 Build APK workflow 並填入 `release_tag`（例如 `v1.0.0`），或推送 `v*` 標籤；更新說明取自 `docs/releases/<tag>.md`
