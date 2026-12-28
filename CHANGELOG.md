# 版本记录 / Changelog

## [v0.4.0](https://github.com/lyh11123/QuietSkip/releases/tag/v0.4.0) · 预览 / Preview

- 开屏按钮可在四角。转屏时重新识别，刷剧面板可位于左右两侧或下方。重叠控件和不明确的关闭符号不触发动作。
- 增加「启动与后台」和「手机管家设置」。开机及同次开机重连分别授权，均默认关闭。手动暂停后不恢复。修复过期任务恢复、旧设置页开关不同步的问题。
- 沿用应用签名，未增加权限。升级前先暂停，升级后确认应用选择和反馈授权，再开始观察。回退前请记录偏好，旧版可能无法覆盖新版安装。

- Recheck controls in all four splash corners and on relocated feed panels. Rotation drops stale candidates. Ambiguous and overlapping controls are skipped.
- Separate, optional recovery on reboot and reconnection. Device-specific settings guides include a generic fallback. Fix stale switches and prevent activation of expired runs.
- Same signing key and permissions. Pause before updating, review selections and feedback consent, then test in observation mode. Record preferences before a rollback as Android may block downgrades.

[验收 / Tests](TESTING.md) · [来源 / Credits](THIRD_PARTY_NOTICES.md) · [PR #3](https://github.com/lyh11123/QuietSkip/pull/3)

## [v0.3.0](https://github.com/lyh11123/QuietSkip/releases/tag/v0.3.0) · 预览 / Preview

横竖屏布局、倒计时判断及防误触。Portrait and landscape layouts, countdown handling and safeguards against unintended actions.
