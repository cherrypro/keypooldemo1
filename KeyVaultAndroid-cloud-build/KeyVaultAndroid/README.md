# KeyVault 口令管家（Android 原生项目）

这是一个 Android 原生 Kotlin 项目，不是网页包装。界面采用深色风格，数据存储在应用私有目录中，不依赖浏览器 Cookie、LocalStorage 或云端账号。

## 当前实现
- 主密码创建与解锁；主密码至少 12 位。
- PBKDF2-HMAC-SHA256（310,000 次迭代）派生 256 位 AES 密钥。
- AES-256-GCM 加密整个口令库；每次保存使用新的 96 位随机 IV。
- 本地添加、编辑、删除和复制账号口令。
- 使用 SecureRandom 生成随机口令。
- Android AutofillService：识别带有 username/emailAddress/password/newPassword autofill hints 的表单；保险箱解锁时提供匹配条目。
- 导出的是加密后的保险箱文件，不是明文 JSON。
- Android `allowBackup=false`，避免系统自动备份应用数据。

## 构建环境
- Android Studio Ladybug 或更新版本
- JDK 17
- Android SDK Platform 35
- Gradle 8.9 / Android Gradle Plugin 8.7.3

## 构建 APK
1. 解压项目 ZIP。
2. Android Studio 选择 **Open**，打开 `KeyVaultAndroid` 文件夹。
3. 等待 Gradle Sync；如提示安装 Android SDK Platform 35，请安装。
4. 选择 **Build > Build Bundle(s) / APK(s) > Build APK(s)**。
5. Debug APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。
6. 将 APK 传到 Android 手机上安装。首次安装可能需要允许该来源安装应用。
7. 打开 KeyVault，设置独立主密码；进入系统设置，将“自动填充服务”切换为 KeyVault。

## 重要限制（当前原型）
- 当前自动填充只处理系统能提供标准 Autofill hints 的字段；不同 APP / 网站的兼容性会有差异。
- 自动填充服务只在应用进程仍持有解锁密钥时工作；进程被系统回收后，需要重新打开并解锁 APP。
- 当前版本未实现生物识别解锁、自动锁定计时、备份导入、剪贴板自动清除、密码泄露检查或安全审计。不要把它当作经过独立审计的成熟密码管理器，也不要先存放银行、支付等最高敏感级别凭据。
- 口令条目中的“网站 / APP 名称”应填写可匹配的域名（如 `example.com`）或应用包名/应用名；自动填充的匹配规则目前是轻量级匹配，正式发布前应增加用户确认的精确关联与身份验证界面。
- 忘记主密码无法恢复数据。请先测试加密备份流程并保留多份副本。

## 安全提示
这是可供开发、构建和试用的初版工程，不是已完成安全评估的商业密码管理器。请在真实使用前进行代码审查、设备兼容性测试和安全测试。

### 关于本次交付
本次交付是 Android Studio 工程源码 ZIP，**不是 APK**。生成环境没有安装 Android SDK/Gradle，且无法连接 Gradle 下载站，因此不能在这里编译或实机验证 APK；不会把未编译文件冒充成可安装 APK。首次构建时可在本机安装 Gradle 8.9，在项目根目录运行 `gradle wrapper --gradle-version 8.9`，然后运行 `./gradlew assembleDebug`（Windows 使用 `gradlew.bat assembleDebug`）。构建成功后再按上面的 APK 路径取包。

## 云端构建（GitHub Actions）

项目包含 `.github/workflows/android-build.yml`。将整个项目上传到你自己的 GitHub 仓库（默认分支 `main` 或 `master`），打开仓库的 **Actions** 页面，选择 **Build Android APK**，点击 **Run workflow**。构建成功后，在该次运行页面底部的 **Artifacts** 下载 `KeyVault-debug-apk`，解压即可得到 `app-debug.apk`。

此工作流使用 GitHub-hosted Ubuntu runner、JDK 17、Gradle 8.9、Android SDK 35。它生成的是用于测试安装的 debug APK，不是经过发布签名的正式商店版本。首次运行需要 GitHub runner 下载 Android/Gradle 依赖。
