# EdiFlow · 漫流

**专为 OriginOS 控制中心设计的漫步者耳机快捷组件。** 把「耳机」放到手电筒、蓝牙这些快捷按钮旁边。下拉控制中心，点一下就能看电量、调降噪、切换环境声。

[**下载正式版 APK**](https://github.com/SnowAmberX/EdiFlow/releases/latest/download/EdiFlow.apk) · [发布说明与校验值](https://github.com/SnowAmberX/EdiFlow/releases/latest)

![EdiFlow 使用示意图。左侧是 OriginOS 控制中心的耳机快捷按钮，右侧是 FitBuds Turbo 面板，显示左右耳及充电盒电量、降噪档位、音质、场景和操控设置。](docs/images/control-center.png)

*图中电量为示例值。快捷按钮的外观与排列由手机系统决定。*

漫流只做控制中心里的快捷操作。桌面图标用来完成首次授权、添加按钮，也可以打开同一个面板。组件不替换系统蓝牙卡片，不提供桌面小部件。配对和连接由系统管理，编辑自定义均衡器等功能仍交给漫步者 App。

## 支持范围

| 项目 | 当前状态 |
| --- | --- |
| 耳机 | **EDIFIER FitBuds Turbo** |
| 系统 | 仅支持 **OriginOS**，需底层 API 33 及以上且允许添加第三方快捷按钮 |
| 真机验证 | iQOO 12 国行版 · OriginOS 7 |
| 权限 | 仅请求「附近的设备」中的蓝牙连接权限，无需 Root、Shizuku、定位、悬浮窗或联网 |

**希望支持另一款耳机？** 长期目标是逐步覆盖漫步者 App 能连接的耳机。各型号的指令与功能有差异，目前只对上表中的型号启用控制。欢迎[提交型号适配请求](https://github.com/SnowAmberX/EdiFlow/issues/new?template=device.yml)或[查看已有请求](https://github.com/SnowAmberX/EdiFlow/issues)。

## 添加「耳机」按钮

1. 下载并安装 [EdiFlow.apk](https://github.com/SnowAmberX/EdiFlow/releases/latest/download/EdiFlow.apk)。在系统蓝牙设置中配对耳机，确认已连接媒体音频。
2. 从桌面打开 **漫流**，允许访问附近的设备，点面板底部的「添加到控制中心」并确认。
3. 如果系统没有弹出确认窗口，下拉控制中心，点编辑按钮，在可用快捷按钮中找到「耳机」，拖到常用位置。
4. 以后直接下拉控制中心，点「耳机」。从这里打开时会隐藏添加按钮。点面板外的空白处或按返回键即可收起。

> 从 Origin-ear 或漫流的本地调试版换到正式版时，签名不同。请先卸载调试版，再安装正式版、重新授权并添加按钮。后续正式版可直接覆盖更新。

## 面板里能调什么

| 功能 | FitBuds Turbo |
| --- | --- |
| 电量 | 分别查看左耳、右耳和充电盒。未读到的数值显示为「—」，盒子报告离线时显示「离线」 |
| 降噪 | 深度、舒适、宽频、防风噪，也可关闭降噪 |
| 环境声 | −3 至 +3 dB，共七档。滑杆跟手预览，松手后才提交变更 |
| 音质 | 经典、低音增强、清晰人声、高音增强和耳机中已有的自定义预设 |
| 场景模式 | 音乐、游戏、空间音效 |
| 操控设置 | 分别设置左右耳的双击、三击和长按，修改会保存在耳机上 |

LDAC 由手机与耳机协商。点音质面板中的 LDAC 行会打开系统蓝牙设置。面板底部的「打开漫步者」可跳转到已安装的漫步者 App。

## 连上了，为什么没有读数？

媒体音频和耳机控制使用不同的蓝牙连接。能听到声音时，控制通道仍可能在等待耳机响应。

- **提示尚未连接**　检查「附近的设备」权限和媒体音频连接。若同时连着两副匹配的耳机，请先只保留目标耳机。
- **只显示部分状态**　先退出其他设备或漫步者 App 的耳机控制页面，再点右上角刷新。漫流只开放已读到状态的设置，修改后会回读确认。
- **关闭面板后**　漫流释放自己的控制连接，不主动断开媒体音频。再次打开时重新读取耳机当前设置。

## 本地构建

构建环境为 Windows、PowerShell 7、JDK 17、Android SDK Platform 36 和 Build Tools 36.0.0。设置 `JAVA_HOME` 和 `ANDROID_HOME` 后运行以下命令。

```powershell
git clone https://github.com/SnowAmberX/EdiFlow.git
Set-Location EdiFlow
./build.ps1 -Test
```

也可传入 `-Jdk` 和 `-Sdk` 指定安装目录。脚本运行纯 Java 测试，编译、签名并验证 [EdiFlow 的 Android 工程](app/src/main)，输出 `build/EdiFlow.apk`。应用使用原生 Android Views，无第三方运行时依赖。

默认构建使用本机生成的 `.local/debug.keystore`，仅供调试。运行 `./build.ps1 -Test -Unsigned` 可生成已对齐的 `build/EdiFlow-unsigned.apk`。未签名的构建产物不能直接安装，正式版请从 [Releases](https://github.com/SnowAmberX/EdiFlow/releases) 下载。

## 参与适配

新型号先确认识别条件和只读状态，再逐项验证控制指令与回读。请勿仅通过放宽蓝牙名称匹配来启用其他型号。

- [设备筛选](app/src/main/java/dev/originear/HeadsetSelection.java)和[连接管理](app/src/main/java/dev/originear/HeadsetLink.java)负责确定当前控制对象。
- [FitBuds Turbo 协议](app/src/main/java/dev/originear/FitBudsProtocol.java)和[控制会话](app/src/main/java/dev/originear/BudsSession.java)负责报文编解码、查询与写后确认。
- [快捷按钮](app/src/main/java/dev/originear/EarTile.java)和[面板](app/src/main/java/dev/originear/PanelView.java)负责入口和显示。
- [本地测试](app/src/test/java/dev/originear)覆盖设备选择、连接状态刷新、蓝牙报文和液滴滑杆几何。具体机型的控制中心行为、耳机回包和设置变更仍需真机验证。

## 参考与致谢

漫流是独立社区项目，与漫步者、vivo 或 iQOO 无官方关联。快捷按钮采用 [Android Quick Settings Tile](https://developer.android.com/develop/ui/views/quicksettings-tiles?hl=zh-cn)。FitBuds Turbo 互操作实现参考了 [HyperEars 的同型号适配记录](https://github.com/silverpoetry/HyperEars/pull/62)、[BES 协议文档](https://github.com/silverpoetry/HyperEars/blob/main/docs/edifier-bes-protocol.md)和 [FitBudsControl 的报文定义](https://github.com/langningchen/FitBudsControl/blob/62a1a89af78b205f5fb170160724e3a0c80260f1/src/FitBudsControl/Bluetooth/FitBudsProtocol.cs)。
