# Spotify 連接提示隱藏

LSPosed 模塊，隱藏 Spotify 網速慢時底部出現的「Slow connection／連接緩慢」提示條，並壓掉提示容器佔用的高度，恢復原生界面間距。

## 功能

- 攔截 Toast、TextView、Snackbar 與 Resources 字符串中的 Slow connection／連接緩慢文本
- 提示容器高度壓縮，底部導航欄恢復原生高度，不改其他間距
- 只作用於 Spotify，不影響其他應用

## 作用域

- `com.spotify.music`（僅此一個）

## 安裝

1. 從 Releases 下載 APK 並安裝
2. 在 LSPosed 管理器啟用「Spotify 連接提示隱藏」
3. 作用域勾選 Spotify
4. 強制停止並重新打開 Spotify

需要 LSPosed API 101+（targetApiVersion 102）。

## 構建

需要 JDK 17、Android SDK build-tools（d8/aapt/zipalign/apksigner）、android.jar 與 libxposed API jar：

```bash
export ANDROID_JAR=/path/to/android.jar
export LIBXPOSED_JAR=/path/to/libxposed-api.jar
export KEYSTORE=/path/to/keystore.jks KEY_ALIAS=k KEYSTORE_PASS=... KEY_PASS=...
./build.sh
```

## 許可證

MIT
