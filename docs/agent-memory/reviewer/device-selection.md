# 耳机切换与控制目标

初审为 2026-12-23 初始化 Git 前的 0.2.0。最后核验于 2026-12-23，基于 a540211 的未提交工作区，应用 ID 已改为 dev.ediflow。依据为静态审查，未操作真机。

Android 的 [BluetoothProfile.ServiceListener](https://developer.android.com/reference/android/bluetooth/BluetoothProfile.ServiceListener) 只报告应用与系统蓝牙服务代理的连接变化。代理保持连接期间，A2DP 耳机仍可能更换。审查 `app/src/main/java/dev/ediflow/` 下 `HeadsetLink` 的候选选择和 `PanelActivity` 的刷新、写入入口时，需要分别检查首次选择和后续操作。

`BudsSession` 在构造时绑定设备。自动更新版本的空闲手动刷新走 `PanelActivity.reload() → HeadsetLink.refresh() → openSession()`，复核当前设备并重建会话，避免部分回包超时后沿用上一轮模式和电量。自动更新还要区分系统 A2DP 仍连接和耳机控制通道仍可用两种状态。`retryControl()` 只在控制通道已释放时重新核对候选，不重放原设置。

`HeadsetLink.change()` 在接受设置操作时读取最新候选，`HeadsetSelection.allows()` 要求唯一匹配的已配对 A2DP 设备仍为原设备。若用户看到 A 的状态后连接已换到 B，原点击不应对 A 或 B 发送设置。`app/src/test/java/dev/ediflow/HeadsetSelectionTest.java` 覆盖候选缺失、设备更换和同型号多副的判定，不覆盖 Android 代理回调或串口时序。

在系统关联确认前，`HeadsetLink.selectedDevice()` 应复查当前 A2DP 唯一候选。设备刚换到 B 时，面板会话仍可能指向 A。多副同型号已配对时，`HeadsetSelection.associationTarget()` 仅优先采用配对列表中仍符合型号的当前候选。API 36 及以上的 `FitBudsCompanionService.onDevicePresenceEvent()` 按关联 ID 解析设备，断开时仅清除对应耳机的电量缓存。`HeadsetSelectionTest` 和 `TileBatteryCacheTest` 分别覆盖候选选择及缓存隔离，仍需另验 Android 回调和设备切换时序。

自动选中新耳机时，还需检查按下到松手之间的目标变化。`PanelView.Choice` 复用同一按钮，`PanelActivity` 的点击回调读取松手时的会话。按住 A 的按钮，等待 B 加载完成再松手，此时单凭最新设备校验不能识别旧手势。Android [View 源码](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/core/java/android/view/View.java) 中 `setEnabled(false)` 会取消待执行的点击和长按回调，但 `onCancelPendingInputEvents()` 不会直接清除已按下状态。

0.2.0 的 `OptionsSheet` 在同一会话中通过 `BudsSession.loadTouches()` 反复查询六个手势。检查本轮仅有五个手势回包时，第六项是否仍显示上轮值或允许写入。`FitBudsProtocolTest` 的单帧手势编号断言不能证明重读时旧值已失效。

`SliderRow` 在降噪与环境声之间复用同一条滑杆。审查时要把当前读数与可点击预设分开核对，并检查触摸开始后、松手前收到新档位或模式回报时，旧手势不会按新刻度提交。
