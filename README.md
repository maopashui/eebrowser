# EE Browser

EE 是一款面向 Android 手机的轻量浏览器。界面使用 Jetpack Compose，页面渲染基于系统 WebView，当前版本 **0.1.55**。

仓库地址：[https://github.com/maopashui/eebrowser](https://github.com/maopashui/eebrowser)

## 当前概况

- 应用名：EE
- 包名：`com.ee.browser`
- 版本：`0.1.55`（versionCode 55）
- 最低系统：Android 8.0（API 26）
- 目标系统：Android 15（API 35）
- 架构：`arm64-v8a`
- 界面语言：中文 / English
- 可作为系统默认浏览器，处理 `http` / `https` 链接

项目仍处于 0.1.x 迭代阶段，功能以日常浏览、下载和页面工具为主。

## 功能

### 浏览

- 多标签页，支持普通标签和无痕标签
- 首页搜索、地址栏输入网址或关键词
- 搜索引擎：必应、Google、百度、DuckDuckGo
- 前进 / 后退、下拉刷新、全屏浏览
- 桌面版 / 手机版 UA，支持自定义 UA
- 页内查找、扫码打开链接
- 网页定位：站点请求位置时弹出授权，系统定位权限按需申请
- 网页摄像头 / 麦克风：人脸验证、视频通话等站点请求时弹出授权
- 网页可拉起外部应用，并支持文件上传与相机采集

### 页面工具

- 文字模式、看图模式
- 页面资源嗅探（视频 / 音频 / 图片 / 文件）
- 网页网络抓包，可查看请求详情并复制 curl
- 查看页面源码
- 用户脚本：菜单打开独立标签页，支持导入、编辑、启用和按站点匹配注入
- Cookies 管理：菜单打开独立标签页，支持导入、编辑；访问对应站点时优先使用已导入的 Cookies
- 按站点标记广告元素

### 下载与分享

- 内置下载器，不依赖系统 DownloadManager
- Android 10+ 保存到公共 Downloads；更低版本保存到应用下载目录
- 支持打开、安装 APK、重命名、分享、批量删除
- 局域网分享：在下载页临时开启 HTTP 服务，同一 Wi‑Fi 下可浏览和下载本浏览器已完成的文件；上传需手动开启。离开下载页或应用进入后台后自动停止

### 广告拦截与隐私

- 基于 AdblockAndroid 的规则拦截，支持自动更新
- 可清理缓存，以及按需清除历史、标签、密码、Cookie
- 无痕标签不写入常规浏览记录

### 资料库与设置

- 书签、历史、首页快捷方式
- 界面夜间模式、网页夜间模式
- 设置默认浏览器

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- Android WebView / AndroidX WebKit
- Room、DataStore
- CameraX、ML Kit 扫码
- AdblockAndroid（`io.github.edsuns`）
- Gradle 8.13、AGP 8.12.3

## 环境要求

- JDK 11+
- Android SDK（compileSdk 36）
- 一台 Android 8.0 及以上的 arm64 设备或模拟器

## 构建

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Release 包启用了代码压缩和资源收缩：

```bash
./gradlew :app:assembleRelease
```

当前工程未内置正式签名配置。本地安装 Release 包时，需要自行签名。

## 权限

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 网页访问、局域网分享 |
| `ACCESS_NETWORK_STATE` | 判断网络状态 |
| `WRITE_EXTERNAL_STORAGE`（仅 API 28 及以下） | 旧系统下载落盘 |
| `REQUEST_INSTALL_PACKAGES` | 安装已下载的 APK |
| `CAMERA` | 扫码、网页摄像头 |
| `RECORD_AUDIO` | 网页麦克风 |
| `MODIFY_AUDIO_SETTINGS` | 网页通话音频 |
| `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` | 网页定位服务 |

应用允许明文 HTTP 流量，以便访问局域网地址和部分站点。

## 目录结构

```text
app/src/main/java/com/ee/browser/
  core/          WebView、导航、安全状态
  data/          Room、偏好设置
  feature/       下载、书签、广告拦截、嗅探、抓包、扫码、局域网分享、用户脚本等
  ui/            Compose 界面
```

本地设计稿、安装包和签名附属文件不纳入版本库。

## 说明

- 当前仅打包 `arm64-v8a`
- 局域网分享是临时能力，需要保持应用在前台
- 下载与站点数据保存在本机，不会随仓库分发
