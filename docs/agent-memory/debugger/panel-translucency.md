# 半透明面板外侧黑屏

核验日期 2026-12-23，iQOO 12，`dev.originear` 0.2.0，工作区未提交。

- 旧版真机用 `MAIN` 和 `OPEN_PANEL` 的等效显式 Intent 打开面板。黑屏时任务仍只有一个 `PanelActivity`，窗口格式保持 `TRANSPARENT`，系统模糊、`BLUR_BEHIND` 与 `DIM_BEHIND` 均启用。窗口边缘取样全部纯黑时，系统任务转储显示桌面不可见。发生黑屏前，同一面板实例后方的桌面可见，窗口边缘取样没有纯黑。核验可在内存中采样面板边缘亮度，不必保存屏幕内容。
- `PanelActivity.onResume()` 通过公开的 `setTranslucent(true)` 重新请求系统合成真实的底层窗口。装入补丁后，两种显式入口及延迟 1.5 秒的前台检查均显示面板任务透明、桌面可见、模糊保留，边缘无纯黑取样。该对照测到了 Activity 入口，真实控制中心点击的折叠过渡仍需另行验证。 [Android Activity.setTranslucent](https://developer.android.com/reference/android/app/Activity#setTranslucent(boolean))
