# 微信右滑返回

适用于 Android / LSPosed 的非官方模块，基于独立右滑版 **0.1.16**。在支持微信原生侧滑的页面扩大右滑起手范围，拖动和上一页预览由微信处理。不使用屏幕截图，不联网，不读取聊天内容。

## 使用

1. 安装自行构建的 APK，在 LSPosed 启用，只勾选微信（`com.tencent.mm`）。
2. 强行停止微信并重新打开。在具备原生返回手势的页面测试点按、慢速右拖和取消。
3. 回退：关闭模块并重新启动微信。

开发基线为一加 15 与微信 8.0.81。不保证所有微信页面、版本或 ROM。浮窗、分屏或焦点切换时会暂停扩宽；横向轮播和图片页仍可能存在手势冲突。没有引入消息时间、快捷引用或朋友圈过滤功能。

## 从源码构建

在 Linux 或 WSL 使用 JDK 17、Android SDK Platform 35、Build Tools 35.0.0、Xposed API 82（仅用于编译）、`zip`。设置 `ANDROID_HOME`、`XPOSED_API_JAR`、`KEYSTORE` 和 `APKSIGNER_KS_PASS`，然后运行 `bash build.sh`，APK 在 `build/`。

自签名用于测试。可用 `keytool -genkeypair -keystore release.jks -alias release -keyalg RSA -keysize 2048 -validity 3650` 创建专用测试密钥；密码不要提交到 Git。用不同密钥签名的 APK 不会覆盖已安装的同包名版本。

## 许可证

本项目自行编写的代码采用 [MIT](LICENSE)。项目与所提及的应用、品牌和服务没有官方关联。
