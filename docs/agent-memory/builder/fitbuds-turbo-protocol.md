# FitBuds Turbo 串口协议与本地验证

最后核验于 2026-12-22。核验对象为工作区初始实现，目录尚未初始化 Git。适用范围为系统已配对且设备名精确匹配的 EDIFIER FitBuds Turbo。

- Turbo 通过 RFCOMM UUID `EDF00000-EDFE-DFED-FEDF-EDFEDFEDFEDF` 交换明文命令，末字节是同帧前面各字节之和的低 8 位。降噪读写为 `0xCC/0xC1`，模式槽为 `0x1B`，环境声的第三字节是 `dB + 6`。声音场景读写为 `0x08/0x09`，音质读写为 `0xD5/0xC4`，手势读写为 `0xF0/0xF1`，手势读回携带手势编号。线协议依据来自两份独立实现的设备资料。[HyperEars BES 协议文档](https://github.com/silverpoetry/HyperEars/blob/main/docs/edifier-bes-protocol.md) [FitBudsControl 协议实现](https://github.com/langningchen/FitBudsControl/blob/62a1a89af78b205f5fb170160724e3a0c80260f1/src/FitBudsControl/Bluetooth/FitBudsProtocol.cs)
- `FitBudsProtocol.Decoder` 将合法查询响应交给 `BudsSession`，每项分别开放，单个手势的回包也只确认对应手势。写后查询匹配目标才确认成功，点当前选择不会重写。电量 `0xF2` 的在线掩码与左右耳数值共同决定单只耳机是否有电量读数，零表示未知。盒状态 `3` 表示离线，状态 `1/2` 时盒电量允许为零。
- 可用 JDK 17 的 `javac --release 8` 编译 `app/src/main/java/dev/ediflow/FitBudsProtocol.java` 和 `app/src/test/java/dev/ediflow/FitBudsProtocolTest.java` 到任务临时目录，再运行 `java -cp <临时目录> dev.ediflow.FitBudsProtocolTest`。本次通过，覆盖命令编码、分包粘包、错包过滤、环境声范围、充电盒在线与离线，以及独立手势报告。此入口无需 Android SDK 或设备，Android 串口连接与 iQOO 12 真机表现另行验证。
