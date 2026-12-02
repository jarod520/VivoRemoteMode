# vivo 远控模式切换 0.1.4

适配 vivo 远控 PC `com.vivo.remotecontrol` 7.0.0.24 (70024)，需要兼容设备 Android 版本的 LSPosed（旧版 Xposed API 82）。

恢复四宫格中的原生 touch_mode 项，不修改系统 APK，不禁用蓝牙，无独立设置界面。

## 安装

从 Releases 下载签名 APK，安装后在 LSPosed 启用模块，仅勾选 vivo 远控 PC，再强制停止并重新打开远控应用。

0.1.0/0.1.1 使用临时调试密钥，升级到固定签名版本时若签名不一致，需要最后一次卸载旧版并重新启用模块。此后同一签名的新版可直接覆盖安装。

## 构建与签名

JDK 17、Gradle 8.9、Android SDK 35、Build Tools 34.0.0。
CI 运行单元测试并构建 release，使用仓库 Actions secret `VRM_SIGNING_BUNDLE`（格式为 PKCS12 密码、冒号、PKCS12 文件的单行 Base64；别名 vivoremotemode）签名，验证签名后才发布。不得将密钥或密码提交到仓库。没有 secret 时只验证构建，不发布 APK。保持签名密钥不变，并安全备份。

## 原理与限制

原有菜单注入保留。0.1.3 在原应用加载四张模式位图时直接缩放为 18dp，保留原生普通态／按下态、菜单与切换逻辑；移除上一版无效的 Drawable 包装。0.1.0 已确认真机出现入口；0.1.3 真机已确认缩放生效，但图标及文字偏上；0.1.4 保留 18dp 图案并居中绘制在透明 24dp 画布内，恢复占位高度，对齐效果待真机确认。

调试日志：`su -c 'logcat -d -s VivoRemoteMode:I'` 可检查四张资源实际缩放前后的像素尺寸。
