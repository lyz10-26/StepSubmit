# StepSubmit · 步数提交

一款轻量级 Android 步数提交工具。填写 Zepp 账号信息、设置目标步数，即可向项目配置的服务提交请求；同时提供卡密管理、会员有效期查询和版本更新检查。

> 当前源码版本：**v2.8**（versionCode：15）  
> Application ID：`cn.steps.simple`  
> 最低系统版本：Android 6.0（API 23）

## 功能特性

- **步数设置与提交**：通过滑动条选择目标步数，支持 **0–98,800** 的输入范围；点击按钮提交，并显示服务响应结果。
- **账号信息管理**：支持显示/隐藏密码；可选择在本机加密保存账号和密码，也可以随时清除。
- **卡密管理**：支持添加已有卡密、按网站规则领取卡密、刷新状态及兑换；本机列表最多保存 5 张卡密。
- **有效期查询**：根据 Zepp 账号查询已兑换权益的状态和到期时间；支持手动重新检查，并提示即将到期或已过期状态。
- **版本更新**：从 GitHub 最新正式 Release 查询版本，检测到新版本且 Release 附带 APK 时提供下载和安装流程。
- **简洁界面**：暖灰背景、白色卡片与橙色强调色，适配常见 Android 屏幕。

> **关于步数为 0：** App 客户端允许选择和提交 0，并在本地校验中接受该值。最终是否执行成功仍由远端服务的业务规则决定；请以 App 返回结果及目标运动平台实际数据为准。

## 使用说明

1. 在 Android 设备上安装 StepSubmit。
2. 在 Zepp 中提前完成微信运动绑定。
3. 打开 App，填写 Zepp 账号和密码。
4. 使用滑动条选择目标步数（0–98,800）。
5. 根据需要勾选“加密记住账号和密码”。
6. 点击“立即提交”，等待服务返回结果。
7. 提交被服务接受后，打开微信运动核对实际同步情况。

### 账号与密码

- 勾选“加密记住账号和密码”后，凭据使用 Android Keystore 生成或保护的密钥，通过 AES-GCM 加密后保存在 App 私有存储中。
- 取消勾选或点击“清除保存的账号”，可清除本机保存的账号凭据。
- 密码输入框默认隐藏，可使用眼睛图标切换显示状态。

### 卡密与有效期

- “我的卡密”区域可添加已有卡密，或按网站提供的规则领取卡密。
- 卡密状态由服务端校验；网络异常或服务响应不明确时，状态可能显示为未知，不应将未知状态视为可用。
- 长按卡密条目可从本机列表移除该记录。
- 有效期查询使用账号信息，不要求再次输入密码；查询结果以服务端实际返回的数据为准。

## 服务与数据说明

本项目不是独立的步数数据平台。提交、卡密和会员状态等功能依赖远端网站接口。

| 功能 | 服务地址 / 接口 |
|---|---|
| 步数提交 | `https://zepp.net.cn/ajax.php?act=yd` |
| 会员有效期查询 | `https://zepp.net.cn/ajax.php?act=check_qq` |
| 卡密兑换 | `https://zepp.net.cn/ajax.php?act=kmsq` |
| 卡密状态检查 / 领取 | `https://zepp.net.cn/ajax.php` |
| 版本检查 | GitHub Releases API（本项目仓库） |
| 每日一言 | `https://v2.jinrishici.com` |

**发送给服务端的信息：**

- 步数提交：Zepp 账号、密码、目标步数。
- 会员查询：Zepp 账号。
- 卡密兑换：账号、密码、卡密。
- 卡密状态检查：待检查的卡密。
- 领取卡密：向网站发起领取请求。

上述业务请求通过 HTTPS 发出。请在使用前确认你信任相关服务，并自行阅读服务网站的规则和隐私政策。项目代码不能控制第三方服务如何处理其收到的数据，也不对第三方服务的可用性、会员权益或提交结果作保证。

## 下载

- [GitHub Releases（正式版 APK）](https://github.com/lyz10-26/StepSubmit/releases)
- [GitHub Actions（构建记录与 Debug 构建产物）](https://github.com/lyz10-26/StepSubmit/actions)

正式版请优先从 Releases 页面下载。Actions 中的 Debug APK 主要用于测试，不等同于正式签名发行包。

## 本地构建

### 环境要求

- JDK 17
- Gradle 8.9
- Android SDK / Build Tools（项目使用 compileSdk 35）
- Android Gradle Plugin 8.7.3

### 构建 Debug APK

克隆仓库：

```bash
git clone https://github.com/lyz10-26/StepSubmit.git
cd StepSubmit
```

构建：

```bash
gradle --no-daemon :app:assembleDebug
```

APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 构建正式 Release APK

正式构建需要配置签名信息。项目 Gradle 配置从环境变量读取：

- `ANDROID_KEYSTORE_PATH`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

执行：

```bash
gradle --no-daemon :app:assembleRelease
```

APK 输出位置：

```text
app/build/outputs/apk/release/app-release.apk
```

请妥善保管签名密钥及密码，不要将密钥文件、密码或 Base64 编码后的密钥提交到仓库。

## GitHub Actions 自动构建与发布

工作流文件：`.github/workflows/android-release.yml`

### 推送到 main

推送到 `main` 分支后，工作流会：

1. 使用 JDK 17 和 Gradle 8.9。
2. 构建 Debug APK。
3. 将 APK 作为 Actions Artifact 上传（保留 30 天）。

### 推送版本 Tag

创建并推送形如 `v2.8` 的 Tag 后，工作流会尝试构建正式签名 APK，并将 APK 附加到对应 GitHub Release。

正式发布前，需要在仓库 Settings → Secrets and variables → Actions 中配置以下 Repository Secrets：

| Secret | 用途 |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | JKS/Keystore 文件的 Base64 内容 |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore 密码 |
| `ANDROID_KEY_ALIAS` | 签名别名 |
| `ANDROID_KEY_PASSWORD` | 签名密钥密码 |
| `ANDROID_CERT_SHA256` | 预期签名证书 SHA-256 指纹 |

工作流会核对实际证书 SHA-256 指纹与 `ANDROID_CERT_SHA256` 是否一致；不一致时会终止正式发布，避免使用错误签名证书。

发布前请确认 `app/build.gradle` 中的 `versionCode` 和 `versionName` 已更新，并且 Tag 指向对应源码提交。

## 项目结构

```text
StepSubmit/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/cn/steps/simple/
│       │   ├── MainActivity.java      # 主界面、提交与更新流程
│       │   ├── ApiClient.java         # HTTPS 请求封装
│       │   ├── StepProtocol.java      # 步数参数校验与提交协议
│       │   ├── Membership.java       # 会员有效期解析
│       │   ├── Redemption.java       # 卡密兑换协议
│       │   ├── CardPanel.java         # 卡密管理界面
│       │   ├── CardStatus.java        # 卡密状态解析
│       │   ├── Vault.java             # 本机加密存储
│       │   ├── QuotePanel.java        # 每日一言
│       │   └── SubmitIndicator.java   # 提交状态指示
│       └── res/                       # 图标与资源
├── tests/                             # 协议与状态解析测试代码
├── .github/workflows/
│   └── android-release.yml            # 自动构建与 Release 工作流
├── build.gradle
└── settings.gradle
```

## 版本信息

### v2.8

- 滑动条最小值调整为 0，最大值为 98,800。
- 移除按上次提交步数限制滑动条下限的逻辑。
- 同步更新步数输入校验与请求参数处理，允许提交 0。
- 调整界面配色与卡片、按钮、滑动条样式。
- 更新版本号：versionCode 15，versionName 2.8。

## 免责声明

本项目仅提供客户端功能和接口调用示例。使用者应遵守 Zepp、微信运动及相关第三方服务的用户协议、使用规则和当地法律法规。请勿使用本项目从事违规操作。第三方接口、网络环境或平台规则变化可能导致部分功能不可用；使用者应自行判断并承担使用风险。

---

**Repository:** [lyz10-26/StepSubmit](https://github.com/lyz10-26/StepSubmit)
