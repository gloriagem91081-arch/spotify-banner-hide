# Spotify 連接提示隱藏

[繁體](README.md) | [简体](README.zh-CN.md) | [English](README.en.md)

[![LSPosed](https://img.shields.io/badge/LSPosed-API%20101%2B-green)](https://github.com/LSPosed/LSPosed)
[![Android](https://img.shields.io/badge/Android-8.0%2B-blue)](https://www.android.com)
[![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)
[![Version](https://img.shields.io/badge/Version-1.10-orange)](#更新日誌)

一個只做一件事的 LSPosed 模塊：隱藏 Spotify 在網速慢時底部出現的「Slow connection／連接緩慢」提示條，讓底部導航欄回到原生位置、貼著屏幕邊框。

聽歌的時候網速一慢，底部就彈出一條提示，把整個界面墊高一節。佔著位置、頂著導航欄，看著難受。這個模塊就是把它徹底去掉，不留空白、不改間距，界面恢復到提示出現前的原生樣子。

## 功能

- **隱藏提示文本**：攔截「Slow connection／連接緩慢／连接缓慢」文本，提示內容不再顯示。
- **壓掉佔位高度**：提示容器高度同步壓到 0，底部導航欄不再被頂高，恢復原生佈局。
- **無閃現**：容器一出現就在同一幀內壓掉。
- **只動提示自身**：其他元素的間距、邊距、對齊一律不碰，恢復時用原始佈局參數，不自創數值。
- **只作用於 Spotify**：作用域只有 `com.spotify.music` ，不影響其他應用。
- **不碰賬號與權限**：不去廣告、不解鎖 Premium、不改播放權限、不改賬號狀態。只隱藏一個界面提示，Spotify服務器看不出任何異常。

## 原理

Spotify 是 Compose 界面，提示文本不走普通 `TextView.setText`，而是經 `Resources.getString` 等資源通道讀取。所以模塊從多條路攔截：

1. **Resources 字符串**：Hook `Resources.getString / getText / getQuantityString / getQuantityText` 全部重載，返回值含 Slow connection／連接緩慢時返回空字符串。Compose 的 `stringResource()` 走這條路。
2. **Toast 與 TextView**：Hook `Toast.makeText` 和 `TextView.setText`，匹配提示文本時不顯示，並壓縮其容器。
3. **提示容器同步壓縮**：慢速提示的容器是導航欄下方獨立的一層（`limited_experience_indicator_container`，實測高 82px）。光去文本不夠，高度還在，導航欄照樣被頂高。模塊 Hook `View.onAttachedToWindow`、`View.setVisibility`、`View.setLayoutParams`，容器一出現就同步設為 `GONE`、高度 0、上下 margin/padding 清零，在繪製前完成。另有定時檢查兜底。
4. **原生佈局恢復**：壓縮前保存每個 View 的原始 visibility、height、margin、padding，文本消失時逐項恢復，回到提示出現前的原生界面。

## 安裝

1. 從 Releases 下載 APK 並安裝。
2. 打開 LSPosed 管理器，啟用「Spotify 連接提示隱藏」。
3. 作用域勾選 **Spotify**（`com.spotify.music`），僅此一個，不要勾其他應用。
4. 強制停止 Spotify，重新打開。
5. 網速慢、提示本應出現時，確認底部無提示條、導航欄貼著邊框、無墊高無閃現。

更新模塊後同樣強制停止並重開 Spotify 即可，不需要重啟手機。

## 作用域

| 應用 | 包名 | 說明 |
| --- | --- | --- |
| Spotify | `com.spotify.music` | 唯一作用域，必須勾選 |

不要把模塊作用域擴大到系統框架或其他應用，沒有必要，也可能引起不可預期的界面問題。

## 兼容性

- **Android**：8.0（API 26）及以上。
- **框架**：LSPosed API 101+（模塊 targetApiVersion 102），官方 LSPosed 即可。
- **Spotify**：Compose 界面版本。實測環境為 MIUI 13 / Android 12，Spotify 當前版本下提示文本、佔位高度、閃現均已解決，導航欄底邊貼回屏幕底。
- Spotify 更新後若提示容器改名或文本通道變化，模塊可能失效，屆時需要更新攔截目標。失效的表現只是提示重新出現，不會影響播放。

## 推薦配合

- **Spotify 沉浸體驗**（`io.github.dsavdai.spotifyimmersive`）：播放頁沉浸狀態欄，界面更乾淨。與本模塊作用域同為 Spotify，互不衝突，配合使用效果更好。可在 LSPosed 模塊倉庫搜尋安裝。

## 常見問題

**提示文本沒了，但下面還是被墊高一節**
舊版本只去文本、沒壓容器。更新到 v1.9 以上，容器高度一併壓掉。

**提示出現一瞬間才消失，有閃現**
輪詢壓縮慢半拍。v1.10 改為同步壓縮，容器出現秒壓掉，不等下一輪檢查。更新後強制停止重開 Spotify。

**裝了沒生效？**
依次檢查：模塊是否啟用、作用域是否勾了 Spotify、是否強制停止後重開。還不行就看 LSPosed 日誌裡本模塊的記錄，確認 `loaded` 和各 hook 是否載入；提示出現時有無同步壓縮記錄。沒有記錄說明 Spotify 版本的提示實現已變化，請帶 Spotify 版本號和日誌反饋。

**會不會被封號？**
本模塊只隱藏本地界面提示，不去廣告、不解鎖 Premium 播放權限、不改賬號狀態，服務器看不到異常。與解鎖類模塊性質不同。但任何 Xposed 模塊的使用風險由使用者自行承擔，見免責聲明。

**影響播放或音質嗎？**
不影響。模塊不碰播放、網絡和賬號邏輯，只處理提示條的文本與容器高度。

**需要重啟手機嗎？**
不需要。安裝或更新後強制停止 Spotify 重開即可。

## 構建

需要 JDK 17、Android SDK build-tools（d8/aapt/zipalign/apksigner）、android.jar 與 libxposed API jar：

```bash
export ANDROID_JAR=/path/to/android.jar
export LIBXPOSED_JAR=/path/to/libxposed-api.jar
export KEYSTORE=/path/to/keystore.jks KEY_ALIAS=k KEYSTORE_PASS=... KEY_PASS=...
./build.sh
```

## 更新日誌

- **v1.10**：同步壓縮提示容器，解決墊高閃現。
- **v1.9**：定位提示容器 `limited_experience_indicator_container`，壓掉 82px 佔位高度，導航欄貼回邊框。
- **v1.8**：導航欄基準高度壓縮。
- **v1.4**：改名「Spotify 連接提示隱藏」。
- **v1.3**：擴攔截 Resources 字符串，適配 Compose 界面。
- **v1.1**：容器高度壓縮，恢復原生間距。
- **v1.0**：首版，Toast/TextView 文本攔截。

## 免責聲明

本模塊為個人學習與界面自訂用途，與 Spotify 及其關聯公司無關，未經其授權或背書。模塊僅隱藏本地界面提示，不提供任何 Premium 權益，不修改賬號訂閱狀態或服務器端權限。使用本模塊產生的任何後果（包括但不限於應用異常、賬號風險）由使用者自行承擔。請遵守 Spotify 服務條款，支持正版訂閱。

## 許可證

MIT
