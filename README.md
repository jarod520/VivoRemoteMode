# vivo 远控模式切换 0.1.0

适配 vivo 远控 PC `com.vivo.remotecontrol` 7.0.0.24 (70024)，需要兼容设备 Android 版本的 LSPosed（旧版 Xposed API 82）。

在远控菜单补回原生 touch_mode 项，保留原生图标及双向切换逻辑。不修改系统 APK，不禁用蓝牙，无独立设置界面。

## 安装

1. 从 Releases 或 Actions 的 Artifacts 下载 APK。
2. 安装并在 LSPosed 启用模块，仅勾选 vivo 远控 PC。
3. 强制停止远控应用，再打开并连接电脑。
4. 在四宫格菜单中查找触摸／指针模式并测试切换。

## 构建

JDK 17、Gradle 8.9、Android SDK 35。执行 `gradle :app:testDebugUnitTest :app:assembleDebug`。

## 原理与限制

只在目标应用主进程和指定版本中 Hook Resources.getStringArray，对 function、function_phone、mac_function 三个数组补回 touch_mode。保留应用自身的自动输入设备检测逻辑。首次发布为测试版，尚未真机验证。若异常，禁用模块并重启远控应用即可恢复。
