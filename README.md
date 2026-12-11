# Grok 国际版 (Grok Intl) · Android

原生 Kotlin 编写的安卓 AI 对话应用。**装好即用，用户不需要填写任何 API Key。**

> 本项目为个人学习与自用的第三方客户端，与 xAI / Grok 官方无任何关联，不构成对任何商标的授权或背书。

## 特性

- 纯 Android 原生实现（Kotlin + 系统 Framework 控件），**没有 WebView 套壳**，不依赖 AndroidX / Jetpack
- 对话走 Pollinations 文本接口，App 内自动按 `grok-4 → grok-3 → grok-2-1212 → openai-fast` 顺序回落，任一模型可用即返回真实回复
- 顶部模型胶囊可一键切换；当前实际回复的模型会以 Toast 提示
- 深色 Grok 风格界面、气泡式对话、输入框自适应高度、消息可选中复制
- 上下文自动裁剪到最近 20 条，避免超长请求
- 错误分型提示：限流 / 鉴权 / 网络 / 模型下线，分别给出可操作的说明
- 图标为项目内置素材（`app/res/mipmap-*`，5 个密度）

## 环境要求

| 项目 | 版本 |
| --- | --- |
| 最低系统 | Android 7.0（API 24） |
| 目标系统 | Android 14（API 34） |
| 语言 | Kotlin 1.9.24 |
| 依赖 | 仅 Android Framework + JDK 8+ 字节码目标 |

## 下载

到 [Releases](../../releases) 页面下载 `Grok-Intl-v1.0.0.apk`，**仅支持 Android**。
安装前需在系统里允许「安装未知来源应用」。

## 构建（不依赖 Gradle）

仓库自带 `build.sh`，直接用 Android SDK 命令行工具链完成 aapt2 → kotlinc → d8 → zipalign → apksigner 全流程：

```bash
# 需要 sdk/ 目录内有 platforms/android-34 与 build-tools/34.0.0
# 需要 dl/kt/ 目录内有 kotlin-compiler-embeddable 等 jar

./build.sh                      # 匿名通道版本（无需 token）
./build.sh <POLLINATIONS_TOKEN> # 把 token 内置进 APK，可解锁 grok 系列模型
```

产物：`out/Grok-Intl-v1.0.0.apk`

## 关于 API Key

- **不内置 token**：App 使用 Pollinations 匿名通道，能对话，但服务端只开放免费模型，grok 系列会返回 404 并自动回落。
- **内置 token**：`./build.sh <token>` 会把 token 写进 `Config.kt` 一起打包，最终用户仍然什么都不用填。
- ⚠️ 安全提示：写进 APK 的 token 是可以被反编译提取的。任何公开分发的包，都请只使用可随时吊销、且额度可接受的 token。

## 目录结构

```
app/
  AndroidManifest.xml
  res/
    values/strings.xml
    mipmap-{mdpi..xxxhdpi}/ic_launcher.png
  src/com/grokchat/intl/
    MainActivity.kt   # 界面与交互
    ChatApi.kt        # 网络层、模型回落、错误分型
    Msg.kt            # 消息模型
    Config.kt         # 端点 / token / 模型优先级
build.sh
```

## License

MIT
