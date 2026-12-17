# 微信符号键 Xposed 模块

适配微信输入法 `4.0.2 (60201)`，仅作用于 `com.tencent.wetype`。

功能：在 26 键全键盘布局中，把原表情键的动作改为打开符号面板，并将按键文字显示为“符”。不修改九宫格布局。

## 实现位置

微信输入法内置布局：

- `assets/keyboard/output/S2ChineseQwertyKeyboard*.json`
- `S3EnglishQwertyKeyboard*.json`
- `S9DoublePinQwertyKeyboard*.json`
- `S17WuBiQwertyKeyboard*.json`
- `S28HandwriteFindWordT26Keyboard*.json`

其中表情键 id 为 `emoji`，原 `touchFunctionCode` 为 `22`；符号面板动作码为 `4`。模块在 `AssetManager.open` 读取匹配布局时动态改写 JSON，不重打包微信输入法。

## 构建

需要 JDK 17、Android Platform 35 和 Build Tools 35。上级目录的 `build_wetype_symbolkey.sh` 是本次使用的无 Gradle 构建脚本，首次构建会自动下载 libxposed API 102 的 AAR。

## LSPosed

本版本使用 libxposed API 102 现代入口，模块元数据位于：

- `META-INF/xposed/module.prop`
- `META-INF/xposed/java_init.list`
- `META-INF/xposed/scope.list`

需要支持 API 102 的 LSPosed 实现。安装后在 LSPosed 中启用“微信符号键”，作用域固定为微信输入法，然后强制停止微信输入法并重新唤起键盘。

如果微信输入法热更新改变了布局字段或动作码，需要按新版本重新适配。
