# 面板连接与状态查询分段定位

最后核验于 2026-12-22，iQOO 12 真机运行 `dev.originear` 0.2.0。依据为未提交的工作区源码，核验时仓库尚未初始化 Git。

- 用 `adb shell dumpsys bluetooth_manager` 检查 `A2dpService` 的活动设备与当前状态机。将目标耳机在同次转储中的设备标识与 `mActiveDevice` 及处于 `Connected` 的状态机标识在本机内存中比对。设备名出现在配对表、连接日志或存储区只能说明有记录。核验时，FitBuds Turbo 同时匹配活动设备和已连接状态机。
- `HeadsetLink.onServiceConnected()` 只在当前 A2DP 快照中找到唯一已配对、名称匹配的候选时开启控制会话。面板「尚未连接耳机」表示这一快照无符合条件的候选。随后采集到的系统蓝牙状态只能证明采集当时的连接状态。
- `BudsSession.receive()` 在 RFCOMM `connect()` 成功并取得输入输出流后才开始查询。`BudsSession.begin()` 的「耳机状态未完整返回」表示查询计时 2.5 秒时，本地写入及 flush 已完成，但应用仍有状态未确认。`PanelActivity.dump()` 的 `firstReportMs=-1` 表示当轮没有可见的电量、模式、场景或音质等状态。真机出现了这一组合。区分耳机无原始回包、解码未接受回包以及超时需要单独的接收和解码证据。
- 同机同耳机对照中，四个空载荷查询连续发送后未收到字节，查询间隔改为 125 ms 后，两次复验均收到电量、降噪和音质回包。后一轮还确认收到有效校验和的两字节 `0x08` 场景帧。`FitBudsProtocol.Decoder` 现在允许 `0x08` 的载荷为一到两字节，场景值仍为首字节。`FitBudsProtocolTest.readsPanelAndIndividualTouches()` 覆盖两种长度，`BudsSession.send()` 对同一批的多个查询使用 125 ms 间隔。最终只读面板复验在 454 ms 收到首个状态，846 ms 完成四项查询。该时间来自一次真机安装后打开面板的观测。
