# 微信符号键 / WeTypeSymbolKey

适配微信输入法 `4.0.2 (60201)` 的 LSPosed 模块，仅作用于 `com.tencent.wetype`。

在 26 键全键盘（QWERTY/T26）中，把原表情键替换为符号面板入口，按键文字显示为“符”。不修改九宫格/T9 布局，也不重打包微信输入法。

符键显隐跟随微信输入法“键盘上显示表情键”设置：开启时显示“符”；隐藏表情键时“符”一起隐藏，数字键正常恢复宽键铺开，不再重叠。

## 安装

1. 从 [Releases](https://github.com/Xposed-Modules-Repo/io.github.gxl946.wetypesymbolkey/releases) 下载并安装 APK。
2. 在支持 libxposed API 102 的 LSPosed 中启用模块。
3. 作用域只选择微信输入法。
4. 强制停止微信输入法后重新唤起键盘。

## 实现

模块在 `AssetManager.open` 读取匹配布局时动态改写 JSON：

- 表情键 id：`emoji`
- 原表情面板动作码：`22`
- 符号面板动作码：`4`

匹配的布局包括中文 QWERTY、英文 QWERTY、双拼、五笔和 T26 手写键盘。

现代模块元数据位于：

- `WeTypeSymbolKey/resources/META-INF/xposed/module.prop`
- `WeTypeSymbolKey/resources/META-INF/xposed/java_init.list`
- `WeTypeSymbolKey/resources/META-INF/xposed/scope.list`

## 构建

需要 JDK 17、Android Platform 35 和 Build Tools 35。运行：

```bash
./build_wetype_symbolkey.sh
```

脚本首次构建时会自动下载 libxposed API 102 AAR。
