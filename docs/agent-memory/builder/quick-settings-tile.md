# 快捷设置磁贴电量图标

核验于 2026-12-25，基于 10bc134 的 0.3.1 工作区修改。

- 动态磁贴由 `app/src/main/java/dev/ediflow/EarTile.java` 的 `showDevice` 交给 `TileIcon.image`。服务入口图标和 `PanelActivity` 添加磁贴时的预览共享 `app/src/main/res/drawable/tile_earbuds.xml`。面板使用的图标由 `PanelView` 单独指定。
- `TileIcon` 用 24×24 坐标绘制到 154×154 位图，并分别缓存离线、已连接无读数和最近一次电量图标。有效电量保存在 1 至 100 的范围内。斜切亮部用 `Path.Op.INTERSECT` 收在圆角轨道内，满电直接绘制实心轨道。
- 从仓库根目录运行 `pwsh -NoProfile -File ./build.ps1 -Test`。测试与调试签名构建已通过。纯 Java 的 `TilePresentationTest` 验证连接和读数决定的轨道显示、斜切方向所用的中心与半宽，以及 1%、99%、100% 边界。Android 实际栅格化和系统染色需要在真机控制中心核对。
