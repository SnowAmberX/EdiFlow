<p align="center">
  <img src="docs/images/ediflow.png" alt="漫流应用图标" width="100" height="100">
</p>

<h1 align="center">EdiFlow · 漫流</h1>

<p align="center">
  <a href="https://github.com/SnowAmberX/EdiFlow/releases/latest"><img src="https://img.shields.io/github/v/release/SnowAmberX/EdiFlow?style=flat-square&amp;label=latest&amp;color=007ec6" alt="最新发布版本"></a>
  <a href="#支持范围"><img src="https://img.shields.io/badge/OriginOS-API%2033%2B-2ea44f?style=flat-square" alt="支持 OriginOS，要求 API 33 及以上"></a>
  <a href="https://github.com/SnowAmberX/EdiFlow/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/SnowAmberX/EdiFlow/build.yml?branch=main&amp;style=flat-square&amp;label=build" alt="main 分支构建状态"></a>
  <a href="https://github.com/SnowAmberX/EdiFlow/stargazers"><img src="https://img.shields.io/github/stars/SnowAmberX/EdiFlow?style=flat-square&amp;label=stars&amp;color=007ec6" alt="GitHub 星标数"></a>
  <a href="https://github.com/SnowAmberX/EdiFlow/releases"><img src="https://img.shields.io/github/downloads/SnowAmberX/EdiFlow/total?style=flat-square&amp;color=007ec6" alt="所有 GitHub Release 附件的总下载次数"></a>
</p>

<p align="center"><strong>为 OriginOS 控制中心设计的漫步者耳机快捷组件。</strong></p>

<p align="center">
  <a href="https://github.com/SnowAmberX/EdiFlow/releases/latest/download/EdiFlow.apk">下载 APK</a> |
  <a href="https://github.com/SnowAmberX/EdiFlow/releases/latest">发布说明</a>
</p>

<p align="center">
  <a href="docs/images/control-center.png"><img src="docs/images/control-center.png" alt="漫流使用示意图，展示应用图标、带斜切电量条的 FitBuds Turbo 横向磁贴和耳机设置面板" width="800"></a>
</p>

<p align="center"><sub>图中电量为示例值，快捷按钮的实际外观与排列由系统决定。</sub></p>

---

把耳机按钮放到手电筒、蓝牙这些快捷按钮旁边。下拉控制中心，点一下就能看电量、调降噪、切换环境声。

桌面图标用来完成首次授权、添加按钮，也可以打开同一个面板。组件不替换系统蓝牙卡片，不提供桌面小部件。配对和连接由系统管理，编辑自定义均衡器等功能仍交给漫步者 App。

## 支持范围

| 项目 | 当前状态 |
| --- | --- |
| 耳机 | **EDIFIER FitBuds Turbo** |
| 系统 | 仅支持 **OriginOS**，需底层 API 33 及以上且允许添加第三方快捷按钮 |
| 真机验证 | iQOO 12 · OriginOS 7 |
| 权限 | 需要「附近的设备」中的蓝牙连接权限。可自行确认系统耳机关联来尝试改善磁贴刷新，无需 Root、Shizuku、定位权限、悬浮窗或联网 |

**希望支持另一款耳机？** 长期目标是逐步覆盖漫步者 App 能连接的耳机。各型号的指令与功能有差异，目前只对上表中的型号启用控制。欢迎[提交型号适配请求](https://github.com/SnowAmberX/EdiFlow/issues/new?template=device.yml)或[查看已有请求](https://github.com/SnowAmberX/EdiFlow/issues)。

## 添加耳机按钮

1. 下载并安装 [EdiFlow.apk](https://github.com/SnowAmberX/EdiFlow/releases/latest/download/EdiFlow.apk)。在系统蓝牙设置中配对耳机，确认已连接媒体音频。
2. 从桌面打开 **漫流**，允许访问附近的设备，点面板底部的「添加到控制中心」并确认。
3. 如果系统没有弹出确认窗口，下拉控制中心，点编辑按钮，在可用快捷按钮中找到「Ediflow」，拖到常用位置。
4. 以后直接下拉控制中心，点耳机图标。从这里打开时会隐藏添加按钮。点面板外的空白处或按返回键即可收起。

### 按钮和电量条

连接一副受支持的耳机后，按钮亮起，默认显示「FitBuds Turbo」。如果你在系统蓝牙设置中改过名，按钮优先显示自定义名称。断开后按钮变灰，显示「Ediflow」，仍可点开面板。

- 耳机图标下方的短条表示剩余电量。双耳都有读数时显示较低的电量，只读到一侧时显示该侧电量。充电盒电量只在面板显示。
- 展开控制中心时，漫流优先复用同一副耳机最近 60 秒的读数。没有可用读数时，会短暂连接耳机，只查询电量，读完就释放。耳机控制通道可能与漫步者 App 短暂冲突。
- 耳机断开或暂时没有电量读数时，图标只显示双耳。图标尺寸和颜色由 OriginOS 控制。
- 如果先展开控制中心再连接耳机，OriginOS 可能冻结漫流，按钮仍显示上次的状态。可收起控制中心再下拉，让按钮重新读取连接状态。

若希望在控制中心保持展开时改善连接状态刷新，可从桌面打开漫流，点「关联耳机」并在系统弹窗中确认。若 OriginOS 把磁贴的长按操作交给漫流偏好设置，也可以从该入口操作。系统关联仅针对已配对的 FitBuds Turbo。关联是可选功能，系统可能要求先开启定位服务。已关联时可取消；取消漫流的关联会停止连接观察，蓝牙配对仍由系统蓝牙设置管理。

> v0.2.0 使用 `dev.originear`。自 v0.3.0 起，漫流使用 `dev.ediflow`，与 v0.2.0 可以并存。从 v0.2.0 迁移时，请重新授予「附近的设备」权限，并在控制中心添加新版的「Ediflow」按钮。相同应用 ID 的调试版与正式版签名不同，无法相互覆盖安装。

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

版本变更见 [更新日志](CHANGELOG.md)。发布前在文件中新增与标签同名的二级标题，例如 `## v0.3.1`。推送正式版本标签后，GitHub Actions 会提取该节正文，附上构建记录和校验值，发布已签名的 APK。

## 参与适配

新型号先确认识别条件和只读状态，再逐项验证控制指令与回读。请勿仅通过放宽蓝牙名称匹配来启用其他型号。

- [设备筛选](app/src/main/java/dev/ediflow/HeadsetSelection.java)和[连接管理](app/src/main/java/dev/ediflow/HeadsetLink.java)负责确定当前控制对象。
- [FitBuds Turbo 协议](app/src/main/java/dev/ediflow/FitBudsProtocol.java)和[控制会话](app/src/main/java/dev/ediflow/BudsSession.java)负责报文编解码、查询与写后确认。
- [快捷按钮](app/src/main/java/dev/ediflow/EarTile.java)和[面板](app/src/main/java/dev/ediflow/PanelView.java)负责入口和显示。
- [本地测试](app/src/test/java/dev/ediflow)覆盖设备选择、连接状态刷新、蓝牙报文和液滴滑杆几何。具体机型的控制中心行为、耳机回包和设置变更仍需真机验证。

## 参考与致谢

漫流是独立社区项目，与漫步者、vivo 或 iQOO 无官方关联。快捷按钮采用 [Android Quick Settings Tile](https://developer.android.com/develop/ui/views/quicksettings-tiles?hl=zh-cn)。FitBuds Turbo 互操作实现参考了 [HyperEars 的同型号适配记录](https://github.com/silverpoetry/HyperEars/pull/62)、[BES 协议文档](https://github.com/silverpoetry/HyperEars/blob/main/docs/edifier-bes-protocol.md)和 [FitBudsControl 的报文定义](https://github.com/langningchen/FitBudsControl/blob/62a1a89af78b205f5fb170160724e3a0c80260f1/src/FitBudsControl/Bluetooth/FitBudsProtocol.cs)。
