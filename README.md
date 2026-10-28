# 视频下载器

一个用于 **技术学习与研究** 的 Android 应用：解析 B 站视频的 DASH 音视频流，本地无损合并为 MP4，并用 Media3 ExoPlayer 流畅播放。

> ⚠️ **合规与风险声明（必读）**
> 本项目仅用于 **Android 开发、接口签名逆向、音视频处理技术学习研究**。
> - 仅允许下载 **你本人拥有完整版权、自行上传** 的 B 站视频；
> - 禁止下载、传播带有版权保护的视频资源；
> - 本应用 **不内置任何账号 / Cookie**，不破解 B 站会员权益（高画质仅在你自己登录且具备相应权益时才可获取）；
> - Cookie 仅保存在本机，不上传任何第三方服务器；
> - 公开仓库存在版权投诉下架风险，**建议设置为私有仓库**。
>
> 请遵守 B 站用户协议与当地法律法规，由此产生的一切后果由使用者自行承担。

---

## 功能特性

- 输入 BV 号或视频链接，自动识别提取 BV
- 内置 B 站 WBI 签名算法，所有需要签名的 API 请求均携带 `wts` + `w_rid`
- 请求带浏览器 UA / Referer、轻量限速、412/429/5xx 自动退避重试，降低风控概率
- Cookie 本地配置（`SESSDATA` / `bili_jct` / `buvid3` / `buvid4`），解锁更高画质 DASH 流
- DASH 音视频轨分离下载、进度实时显示、支持开始/暂停/继续/删除队列管理
- FFmpeg-Kit 本地无损合并（`-c copy` 流拷贝，H.264/H.265 均适用），严格保证音画同步
- Media3 ExoPlayer 播放（硬件解码 + 大缓冲）；也支持调用系统播放器打开
- 成品保存到公共存储 `Movies/视频下载器`，兼容 Android 13+ 分区存储规范
- GitHub Actions 自动编译 Release APK，打 tag 自动发布到 Release 页

## 技术栈

| 模块 | 技术 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose + Material3 |
| 网络 | OkHttp + Retrofit + Gson |
| 播放器 | AndroidX Media3 ExoPlayer |
| 合并 | FFmpeg-Kit |
| 存储 | Scoped Storage / MediaStore |

---

## 项目结构

```
BiliDown/
├── .github/workflows/build-apk.yml   # CI：自动编译 + 发布 Release
├── gradle/
│   ├── libs.versions.toml            # 依赖版本目录
│   └── wrapper/                      # Gradle Wrapper（含 gradle-wrapper.jar）
├── gradlew / gradlew.bat
├── build.gradle.kts                  # 根工程脚本
├── settings.gradle.kts
├── gradle.properties
├── .gitignore
├── README.md
└── app/
    ├── build.gradle.kts              # Module 依赖配置
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/                      # 主题、字符串、图标等资源
        └── java/com/videodownloader/app/
            ├── BiliDownApp.kt        # Application
            ├── MainActivity.kt       # 入口 & 简易导航
            ├── data/
            │   ├── api/              # WBI 签名、网络层、仓库、接口模型
            │   └── local/            # Cookie 本地存储
            ├── download/             # 下载队列、MediaStore 写入
            ├── ffmpeg/               # FFmpeg 合并逻辑
            ├── player/               # ExoPlayer 封装
            └── ui/                   # Compose 页面 + ViewModel
```

---

## 使用教程

### 1. 获取 Cookie（解锁高画质，可选）

1. 用电脑浏览器登录 [bilibili.com](https://www.bilibili.com)；
2. 按 `F12` 打开开发者工具 → 切到 `Network`（网络）面板，刷新页面；
3. 找到任意一个 `api.bilibili.com` 的请求 → 在 `Request Headers` 里复制 `Cookie`；
4. 从整段 Cookie 中找出 `SESSDATA`、`bili_jct`、`buvid3`、`buvid4` 四个字段的值；
5. 打开 App → 右上角 `Cookie` → 分别粘贴 → `保存`。

> 说明：未配置 Cookie 时，通常只能解析到低画质（如 360P/480P）。拥有大会员等权益的账号登录态才能解析到 1080P 高码率、4K、HDR 等；项目本身不提供任何账号或 Cookie，也不“破解”会员。

### 2. 解析并下载

1. 首页输入框粘贴 BV 号或完整链接，例如 `BV1GJ411x7h7`；
2. 点击 `解析`，下方列出可用画质；
3. 选择画质 → 点击 `下载`，任务进入队列并显示实时进度；
4. 下载完成后会自动合并并保存到 `Movies/视频下载器`。

### 3. 播放

- 下载列表中点 `播放`，使用内置 ExoPlayer 播放；
- 播放页右上角 `系统播放器` 可调用系统播放器打开同一文件。

---

## 本地编译教程

### 方式 A：Android Studio（推荐）

1. 安装 [Android Studio](https://developer.android.com/studio)（内置 JDK 17 + SDK）；
2. `File → Open` 打开本工程目录，等待 Gradle 同步完成；
3. 真机开启「开发者选项 → USB 调试」，连接手机；
4. 顶部选择目标设备，点击 ▶ 直接运行 Debug 包。

### 方式 B：命令行构建 Debug 包

```bash
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### 方式 C：签名打出 Release 包

**生成签名证书（keystore）**

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias bilidown \
  -keyalg RSA -keysize 2048 -validity 10000
```

**配置签名信息**：在工程根目录新建 `keystore.properties`（已被 .gitignore 忽略，不要提交）：

```properties
storeFile=release.keystore
storePassword=你的store密码
keyAlias=bilidown
keyPassword=你的key密码
```

其中 `storeFile` 可以是 `release.keystore`（放在工程根目录）或绝对路径。

**打包**

```bash
./gradlew :app:assembleRelease
# 带正式签名的产物：app/build/outputs/apk/release/app-release.apk
```

> 若未配置 `keystore.properties`，`assembleRelease` 会自动退化为 debug 签名，保证能快速产出可安装 APK（不适合上架/升级覆盖）。

---

## GitHub 自动打包 & Release 教程

> 签名策略：CI 会自动判断 4 个签名 Secret（`KEYSTORE_B64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`）是否**齐全**——
> - **4 个 Secret 齐全** → 产出**正式签名** Release APK；
> - **任一缺失** → 跳过自定义签名、回退 debug 签名，产出**测试 Release APK**（可直接安装，无需本地 jks）。
>
> 两种情况下，CI 都会把 APK 上传到 `Artifacts` 与 `Releases`，因此**即使完全不在本地生成 jks 密钥，也能拿到可安装 APK**。

### 1. 上传源码到 GitHub（无需本地 jks）

**方式 A：电脑端 git 命令**

```bash
git init
git add .
git commit -m "init BiliDown"
git branch -M main
git remote add origin https://github.com/<你的用户名>/<仓库名>.git
git push -u origin main
```

**方式 B：手机直接上传（推荐，零本地密钥）**

在手机上即可把本项目全部源码传到 GitHub：

1. 电脑/手机浏览器打开 GitHub，`New repository` 新建一个 **私有** 仓库（不要勾选任何初始化文件）；
2. 打开手机上的 GitHub App（或浏览器访问仓库页面）→ `Add file` → `Upload files`；
3. 把本项目的源码文件夹整体拖入 / 选择上传（**不要**上传 `build/`、`.gradle/`、`*.jks`、`*.apk` 等，`.gitignore` 已自动忽略）；
4. `Commit changes` 提交到 `main` 分支。

> 说明：你也可以用文件管理器 + GitHub 网页端逐个目录上传；核心是 `.github/workflows/build-apk.yml` 与 `app/`、`gradle/` 等源码文件都在仓库里即可。无需任何本地 jks 密钥，未配置 Secret 时 CI 会自动回退 debug 签名出包。

### 2. 推送代码即自动编译 + 发布 Release

只要 `main` / `master` 分支有提交（或手动点 `Actions → Run workflow`），`.github/workflows/build-apk.yml` 会自动：

1. 编译 Release APK（未配 Secret 时为**测试 Release（debug 签名）**）；
2. 把 APK 上传为 workflow artifact；
3. 把 APK 发布/更新到固定 `latest` Release（标记为 **pre-release**，可反复覆盖更新）。

下载方式（任选其一）：
- **Releases 页**：仓库页面 → `Releases` → `latest`（Pre-release）→ 下载 `.apk`；
- **Artifacts**：仓库页面 → `Actions` → 最近一次成功运行 → 底部 `Artifacts` 下载 `BiliDown-release-apk`。

### 3. 打 tag 发布正式版本

```bash
git tag v1.0.0
git push origin v1.0.0
```

推送 `v*` 形式的 tag 后，CI 会用 **tag 名作为版本号** 创建正式 Release（`makeLatest` 置为最新、非 pre-release）并上传 APK。

下载方式：仓库页面 → `Releases` → `v1.0.0` → 下载 `.apk`。

### 4.（可选）配置正式签名 Secrets，出正式签名 APK

> 只想快速拿到可安装测试包**可跳过本节**；只有需要「正式签名、可覆盖升级、可上架」时才配置。

在仓库 `Settings → Secrets and variables → Actions` 添加四个 Secret：

| Secret 名 | 内容 |
| --- | --- |
| `KEYSTORE_B64` | `base64 -w0 release.jks` 的输出 |
| `KEYSTORE_PASSWORD` | 密钥库（store）密码 |
| `KEY_ALIAS` | 别名，如 `bilidown` |
| `KEY_PASSWORD` | 密钥（key）密码 |

先生成本地 jks 并转 base64：

```bash
keytool -genkeypair -v \
  -keystore release.jks \
  -storetype JKS \
  -alias bilidown \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks
```

把输出的 base64 填入 `KEYSTORE_B64`。四个 Secret 配置齐全后重新触发（push/tag/手动 run），CI 会自动解码 keystore 生成 `keystore.properties` 并正式签名。

---

## 高频踩坑点

1. **FFmpeg-Kit 版本与可用性（重要）**：原 `com.arthenica:ffmpeg-kit-*` 已于 2025-04 从 Maven Central 全部下架，官方已停更，直接引 `6.0-2` 会报 `Could not find com.arthenica:ffmpeg-kit-*`。本项目改用 API 完全兼容（同为 `com.arthenica.ffmpegkit` 包）且仍在维护的 fork：`io.github.maitrungduc1410:ffmpeg-kit-full:8.1.2`（LGPL 全量包，含原生 `mpeg4` 编码器用于兜底重编码）。若要用别的 fork，只需保持 `com.arthenica.ffmpegkit` 包名即可让代码零改动。
2. **FFmpeg-Kit ABI 分包**：需指定 `abiFilters`（arm64-v8a / armeabi-v7a），否则默认全 ABI 会显著增大 APK。
3. **WBI 密钥与置换表会更新**：`wbi_img` 的 img/sub key 每次从 nav 接口动态获取（本项目已封装）；但 `MIXIN_KEY_ENC_TAB` 若被 B 站更新会导致签名失效（返回 403 / “请求被拦截”），届时需同步更新 `WbiSignUtil`。
4. **风控 412/403**：务必带 `User-Agent`、`Referer`，并做限速与退避重试（本项目已在 OKHttp 拦截器内置）。下载 CDN 文件时也必须带 `Referer`，否则部分 CDN 直接 403。
5. **音画同步/卡顿/花屏**：首选 `-c copy`（无损、秒级、天然同步）。不要在合并时无谓重编码。`+faststart` 可让 MP4 快速起播。
6. **Android 13+ 存储权限**：写公共目录走 MediaStore（`RELATIVE_PATH` + `IS_PENDING`），无需 `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下需要）。播放 content:// URI 时注意授予读权限。
7. **GitHub 打包签名**：CI 默认 debug 签名，可安装但每次签名不同，无法覆盖升级；正式发布必须配置 keystore Secrets（见上）。
8. **B 站接口变更**：`fnval`、画质码、DASH 字段名（`baseUrl`/`base_url`）可能随版本调整，需留意官方接口变动并同步更新模型与常量（见 `BiliConfig` / `BiliModels`）。
9. **Gradle/JDK 版本**：本项目使用 Gradle 8.11.1 + AGP 8.7.3 + JDK 17。请保持 JDK 为 17（CI 已固定），过高 JDK 可能导致 AGP 不兼容。
10. **首次构建需联网**：Maven Central / Google 仓库需能访问（大陆网络可能需配置镜像）。

---

## License

仅作学习研究用途，请勿用于任何违反 B 站服务条款或当地法律的用途。