# Spotify 连接提示隐藏

[繁體](README.md) | [简体](README.zh-CN.md) | [English](README.en.md)

[![LSPosed](https://img.shields.io/badge/LSPosed-API%20101%2B-green)](https://github.com/LSPosed/LSPosed)
[![Android](https://img.shields.io/badge/Android-8.0%2B-blue)](https://www.android.com)
[![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)
[![Version](https://img.shields.io/badge/Version-1.10-orange)](#更新日志)

一个只做一件事的 LSPosed 模块：隐藏 Spotify 在网速慢时底部出现的「Slow connection／连接缓慢」提示条，让底部导航栏回到原生位置、贴着屏幕边框。

听歌的时候网速一慢，底部就弹出一条提示，把整个界面垫高一节。占着位置、顶着导航栏，看着难受。这个模块就是把它彻底去掉，不留空白、不改间距，界面恢复到提示出现前的原生样子。

## 功能

- **隐藏提示文本**：拦截「Slow connection／連接緩慢／连接缓慢」文本，提示内容不再显示。
- **压掉占位高度**：提示容器高度同步压到 0，底部导航栏不再被顶高，恢复原生布局。
- **无闪现**：容器一出现就在同一帧内压掉。
- **只动提示自身**：其他元素的间距、边距、对齐一律不碰，恢复时用原始布局参数，不自创数值。
- **只作用于 Spotify**：作用域只有 `com.spotify.music` ，不影响其他应用。
- **不碰账号与权限**：不去广告、不解锁 Premium、不改播放权限、不改账号状态。只隐藏一个界面提示，Spotify服务器看不出任何异常。

## 原理

Spotify 是 Compose 界面，提示文本不走普通 `TextView.setText`，而是经 `Resources.getString` 等资源通道读取。所以模块从多条路拦截：

1. **Resources 字符串**：Hook `Resources.getString / getText / getQuantityString / getQuantityText` 全部重载，返回值含 Slow connection／连接缓慢时返回空字符串。Compose 的 `stringResource()` 走这条路。
2. **Toast 与 TextView**：Hook `Toast.makeText` 和 `TextView.setText`，匹配提示文本时不显示，并压缩其容器。
3. **提示容器同步压缩**：慢速提示的容器是导航栏下方独立的一层（`limited_experience_indicator_container`，实测高 82px）。光去文本不够，高度还在，导航栏照样被顶高。模块 Hook `View.onAttachedToWindow`、`View.setVisibility`、`View.setLayoutParams`，容器一出现就同步设为 `GONE`、高度 0、上下 margin/padding 清零，在绘制前完成。另有定时检查兜底。
4. **原生布局恢复**：压缩前保存每个 View 的原始 visibility、height、margin、padding，文本消失时逐项恢复，回到提示出现前的原生界面。

## 安装

1. 从 Releases 下载 APK 并安装。
2. 打开 LSPosed 管理器，启用「Spotify 连接提示隐藏」。
3. 作用域勾选 **Spotify**（`com.spotify.music`），仅此一个，不要勾其他应用。
4. 强制停止 Spotify，重新打开。
5. 网速慢、提示本应出现时，确认底部无提示条、导航栏贴着边框、无垫高无闪现。

更新模块后同样强制停止并重开 Spotify 即可，不需要重启手机。

## 作用域

| 应用 | 包名 | 说明 |
| --- | --- | --- |
| Spotify | `com.spotify.music` | 唯一作用域，必须勾选 |

不要把模块作用域扩大到系统框架或其他应用，没有必要，也可能引起不可预期的界面问题。

## 兼容性

- **Android**：8.0（API 26）及以上。
- **框架**：LSPosed API 101+（模块 targetApiVersion 102），官方 LSPosed 即可。
- **Spotify**：Compose 界面版本。实测环境为 MIUI 13 / Android 12，Spotify 当前版本下提示文本、占位高度、闪现均已解决，导航栏底边贴回屏幕底。
- Spotify 更新后若提示容器改名或文本通道变化，模块可能失效，届时需要更新拦截目标。失效的表现只是提示重新出现，不会影响播放。

## 推荐配合

- **Spotify 沉浸体验**（`io.github.dsavdai.spotifyimmersive`）：播放页沉浸状态栏，界面更干净。与本模块作用域同为 Spotify，互不冲突，配合使用效果更好。可在 LSPosed 模块仓库搜寻安装。

## 常见问题

**提示文本没了，但下面还是被垫高一节**
旧版本只去文本、没压容器。更新到 v1.9 以上，容器高度一并压掉。

**提示出现一瞬间才消失，有闪现**
轮询压缩慢半拍。v1.10 改为同步压缩，容器出现秒压掉，不等下一轮检查。更新后强制停止重开 Spotify。

**装了没生效？**
依次检查：模块是否启用、作用域是否勾了 Spotify、是否强制停止后重开。还不行就看 LSPosed 日志里本模块的记录，确认 `loaded` 和各 hook 是否载入；提示出现时有无同步压缩记录。没有记录说明 Spotify 版本的提示实现已变化，请带 Spotify 版本号和日志反馈。

**会不会被封号？**
本模块只隐藏本地界面提示，不去广告、不解锁 Premium 播放权限、不改账号状态，服务器看不到异常。与解锁类模块性质不同。但任何 Xposed 模块的使用风险由使用者自行承担，见免责声明。

**影响播放或音质吗？**
不影响。模块不碰播放、网络和账号逻辑，只处理提示条的文本与容器高度。

**需要重启手机吗？**
不需要。安装或更新后强制停止 Spotify 重开即可。

## 构建

需要 JDK 17、Android SDK build-tools（d8/aapt/zipalign/apksigner）、android.jar 与 libxposed API jar：

```bash
export ANDROID_JAR=/path/to/android.jar
export LIBXPOSED_JAR=/path/to/libxposed-api.jar
export KEYSTORE=/path/to/keystore.jks KEY_ALIAS=k KEYSTORE_PASS=... KEY_PASS=...
./build.sh
```

## 更新日志

- **v1.10**：同步压缩提示容器，解决垫高闪现。
- **v1.9**：定位提示容器 `limited_experience_indicator_container`，压掉 82px 占位高度，导航栏贴回边框。
- **v1.8**：导航栏基准高度压缩。
- **v1.4**：改名「Spotify 连接提示隐藏」。
- **v1.3**：扩拦截 Resources 字符串，适配 Compose 界面。
- **v1.1**：容器高度压缩，恢复原生间距。
- **v1.0**：首版，Toast/TextView 文本拦截。

## 免责声明

本模块为个人学习与界面自定义用途，与 Spotify 及其关联公司无关，未经其授权或背书。模块仅隐藏本地界面提示，不提供任何 Premium 权益，不修改账号订阅状态或服务器端权限。使用本模块产生的任何后果（包括但不限于应用异常、账号风险）由使用者自行承担。请遵守 Spotify 服务条款，支持正版订阅。

## 许可证

MIT
