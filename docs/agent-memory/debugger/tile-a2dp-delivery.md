# 控制中心磁贴的 A2DP 广播延迟

最后核验于 2026-12-23，iQOO 12（OriginOS 7，Android API 37），EdiFlow 0.2.0 工作区未提交。

## 旧应用 ID dev.originear 的冻结证据

- 保持控制中心展开后连接 FitBuds Turbo。磁贴仍显示灰色 Ediflow 时，系统 A2DP 状态机为 `STATE_CONNECTED`，`dumpsys activity services dev.originear/.EarTile` 显示 SystemUI 已绑定服务，应用持有 `BLUETOOTH_CONNECT`。`dumpsys activity broadcasts dev.originear` 中两个 A2DP `BroadcastRecord` 的本应用动态接收器均标为 `DEFERRED`。仅确认服务存在或接收器已注册，无法证明应用实际收到了事件。 [Android 14 广播延迟行为](https://developer.android.com/about/versions/14/behavior-changes-all#cached-apps)
- 同机转储中的 A2DP Intent 包含 `FLAG_RECEIVER_INCLUDE_BACKGROUND`。中间版本曾改用清单接收器，但最新灰色复现时，系统将 6 个发给 `EarTile$ConnectionReceiver` 的清单投递也标记为 `DEFERRED`。同时 FitBuds Turbo 已是活动设备，A2DP 为 `STATE_CONNECTED`，SystemUI 绑定仍在，进程的 `curProcState` 和 `setProcState` 均为 19。改变清单注册方式无法解决该设备的实测投递延迟。 [Android 17 广播调度源码](https://android.googlesource.com/platform/frameworks/base/+/android17-release/services/core/java/com/android/server/am/BroadcastRecord.java)
- 后续移除了清单接收器。`EarTile.Listening` 仅在可见期间注册 `AudioDeviceCallback`，A2DP 音频输出变化触发有限的连接复核，仍由系统 A2DP 快照和耳机匹配决定显示。`A2dpRefreshTest` 验证无快照或无关输出无法选中耳机，同地址输出可以解除过期的断开状态。构建测试已通过，但安装该版后同场景仍能复现灰色磁贴。系统音频转储没有该回调实际投递的证据。
- 音频回调版本复现时，FitBuds Turbo 已是活跃的 A2DP 设备且为 `STATE_CONNECTED`，SystemUI 仍绑定 EarTile。真机读取目标进程所属 cgroup，`cgroup.events` 报告 `frozen 1`，`cgroup.freeze` 为 `1`。同一时刻 `/proc/<pid>/status` 为 `S`，活动管理器的常规缓存优化器字段为 `isFrozen=false`。判断此机进程能否运行应以进程 cgroup 的冻结状态为准。冻结期间，应用内的音频回调、定时器和轮询都无法及时执行，因此仅改用进程内监听或快照无法保证磁贴在同屏重连时刷新。
- 同一控制中心保持展开时，旧包先执行 `cmd activity unfreeze --sticky dev.originear`，随后执行普通 `unfreeze`。目标进程的 `cgroup.events` 仍为 `frozen 1`。核对应读取目标进程在 `/proc/<pid>/cgroup` 中的实际 cgroup 路径并检查 `cgroup.events`，shell 回执不能证明解冻成功。

## 新应用 ID `dev.ediflow` 的伴侣设备验证

本轮仅启用系统 Companion Device Manager 关联 FitBuds Turbo（`notifyOnDeviceNearby=true`），未配置后台白名单或使用 Shizuku。用户自行确认关联，退出漫流至桌面，保持控制中心展开完成连接和断开。

- 复用方法。通过 ADB 只读比对 `dumpsys companiondevice`、`dumpsys activity services dev.ediflow`、活动 A2DP、`cmd activity isfrozen dev.ediflow` 及同一进程的 `cgroup.events`。只截取目标磁贴核对名称、亮暗和电量环。

| 操作与 A2DP | `FitBudsCompanionService` | 进程 cgroup | 磁贴 |
| --- | --- | --- | --- |
| 初始无活动耳机，EarTile 已绑定 | 未绑定 | `frozen 1` | 灰色 |
| 取出，FitBuds Turbo 成为活动设备 | 已绑定 | `frozen 0` | 自动亮起，显示耳机名和蓝色电量环 |
| 合盖，活动耳机断开 | 解除绑定 | `frozen 1` | 自动恢复灰色 |

用户确认同一控制中心画面内的两次自动变化。证据覆盖本机本次关联后的双向刷新。重启、撤销关联和 API 33–35 未验证。
