# QuietSkip · 轻跳

[简体中文](README.md) · [Android preview](https://github.com/lyh11123/QuietSkip/releases/tag/v0.4.0) · [Test matrix](TESTING.md) · [Changes](CHANGELOG.md) · [Build](BUILD.md) · [Credits and licenses](THIRD_PARTY_NOTICES.md)

QuietSkip handles explicit splash-ad controls in the Android apps you select. It can also help with in-feed ads in one drama app. There are no coordinates to enter or rule subscriptions to manage. **Fresh installs are paused with an empty app list, observation on, and feedback off.**

> [LiTiaotiao (李跳跳), documented by rongzhiy](https://github.com/rongzhiy/LiTiaotiao), inspired the splash-ad workflow. QuietSkip implements its own logic and includes no LiTiaotiao code, rules or APKs. [All credits](THIRD_PARTY_NOTICES.md)

## Try observation first

Android 8.0 or newer. The interface is in Chinese. Download [QuietSkip-v0.4.0.apk](https://github.com/lyh11123/QuietSkip/releases/download/v0.4.0/QuietSkip-v0.4.0.apk) and compare its hash with [SHA256SUMS.txt](https://github.com/lyh11123/QuietSkip/releases/download/v0.4.0/SHA256SUMS.txt). In Windows PowerShell, run `Get-FileHash .\QuietSkip-v0.4.0.apk -Algorithm SHA256`.

1. Tap **选择应用** (Select apps). Select a non-system app with a launcher icon, then tap **保存并暂停** (Save and pause). Avoid banking, payment, authentication and messaging apps.
2. For in-feed support, tap **选择刷剧应用** (Select drama app) and choose one of those apps again. For example, [Hongguo](https://sj.qq.com/appdetail/com.phoenix.read) uses `com.phoenix.read`. Skip this step for splash ads alone.
3. Tap **无障碍设置** (Accessibility settings). Review the prompt, then enable **轻跳 QuietSkip** manually if you agree. Respect device and administrator restrictions.
4. Keep **仅观察** (Observe only) on and tap **开始观察**. Return Home, open the target and wait for an ad. Back in QuietSkip, check **最近结果** (Last result) and **观察命中** (Observations). Observation sends no tap, swipe or feedback.
5. If detection works for your screens, turn observation off and tap **开始自动跳过** (Start automation). The bottom button **暂停轻跳** pauses the service. Start again after edits. Select **关闭刷剧广告处理** to return to splash ads only.

Before upgrading, pause the app. After upgrading, check your selections and feedback consent, then try observation again.

The screenshots show v0.4.0 on an Android 9 emulator.

<img src="docs/start.png" width="216" alt="Portrait onboarding with an empty selection">　<img src="docs/landscape.png" width="515" alt="Wide layout with two columns and a persistent action bar">

## Startup and background controls

Use **启动与后台** to opt in. Both switches start off and require separate confirmation. Pick a target, enable accessibility and start a session yourself.

- **开机后恢复运行** resumes a running session on a later boot when Android reconnects the accessibility service.
- **服务重连后恢复运行** covers reconnection within the same boot.

A manual pause takes priority. Unknown or stale boot records leave the service paused. A restored session retains observation or automation and any separately authorized frequency feedback. Pause first, then turn off accessibility in Android settings to disable the service.

Open **手机管家设置** and tap **切换** to change the detected device guide. **轻跳应用信息** opens app details. **查看系统电池优化** opens Android’s battery optimization list. Start with the defaults. If interruptions persist, look up background activity on OPPO, OnePlus or realme, background autostart on Xiaomi, Redmi or POCO, or autostart and background power on vivo or iQOO. Android-compatible Huawei and Honor devices have app launch settings. On Samsung, review sleeping apps. A generic Android guide is available.

Some systems also offer a lock in Recents. Menu labels vary by software version. Relaxing limits can increase battery use. QuietSkip cannot grant itself a permission, guarantee process survival or override Force stop. See [vendor documentation](THIRD_PARTY_NOTICES.md).

Scroll down for both switches. The first image shows the defaults. The second shows the guide picker after manually enabling recovery for testing. Selecting a brand only changes the help text.

<img src="docs/recovery.png" width="225" alt="Both recovery options off">　<img src="docs/devices.png" width="225" alt="Android device family picker">

## During an episode

Rotation drops pending targets and pending feedback. QuietSkip checks the new layout and locates the explicit close row relative to a recognized panel, including left and right panels. If accessible controls are missing, dismiss the ad manually.

| On screen | Automatic behavior |
| --- | --- |
| A countdown such as “1s 后可继续上滑观看” | Wait for an explicit ready signal. A timer alone cannot authorize an action. |
| An ad badge beside “上滑继续观看剧集” or a supported lower-screen drama prompt | Prefer a unique explicit “跳过广告” or “Skip ad” button. Otherwise swipe upward once through a clear central path on a single near-fullscreen display, in either orientation. |
| The “我不想看” ad sheet is open | Check its title, reasons, controls and layout. Prefer “关闭此条广告” (close this ad). Never select a generic ×, purchase, report or unrelated reason. Suppress the player behind the sheet. |
| An ad badge alone, missing controls, an obstructed gesture path, a changed window or checkout text | Abandon the action. No blind coordinate taps. |

**Frequency feedback is optional and off by default.** Skipping, swiping and closing the current ad work without it. A second confirmation enables **自动反馈「广告密集」**, which may send feedback to the selected app and affect recommendations. QuietSkip may open a recognizable ad menu when no direct action is available. It can choose “广告密集” or “广告太密集” only in a menu it just opened, when the reason is unambiguous and no direct close option is visible. An unfamiliar menu may need manual dismissal. Reselecting the target requires consent again.

- Menu attempts within one process are at least 60 seconds apart, even across changes of target app. A pending menu expires after 2.4 seconds. QuietSkip briefly waits for a late close action. Replacing the recognized heading or feedback control cancels the pending feedback.
- The foreground window and overlapping controls are checked again before acting. A bottom “立即购买” offer must be clearly separate from the swipe path. Rotation, split screens or other overlays can suppress an action.
- A gesture takes over touch input briefly. Avoid simultaneous touches. Another ad requires a return to ordinary content. Tap **遇到广告会怎么处理？** for guidance.
- Observation and action counters are process-local. **已发送** means Android accepted a request. It cannot confirm whether the ad was dismissed.

## Splash screens and privacy

A launcher transition opens a short window of up to 3.5 seconds and six checks. A small, visible, clickable control in one of the four corners must explicitly say “跳过广告” or “Skip ad”. Ambiguous labels, generic skip buttons, locked devices and changing targets can suppress automation. Accessibility events cannot distinguish every cold launch from every return.

The [Android accessibility service](https://developer.android.com/guide/topics/ui/accessibility/service) receives foreground window events when running. It inspects splash controls briefly in selected apps and checks visible nodes and window overlap on relevant feed events in the selected drama app. It uses system gestures for swiping. Only package identities, installation times, target selection, mode switches, device guide choice and the boot count associated with a running session are stored. Reselect reinstalled apps. Disable the service in system settings to stop using it. Clear app data to remove selections.

There is no Internet permission, screenshot capture, persistent overlay, continuous polling, analytics or ad SDK. Actual power and memory use vary by device and app. No battery exemption is required.

## Verification and limits

Automated v0.4.0 checks cover moving controls, overlaps, restarts, reconnects, manual pause and returning to an old settings screen. Some video ads expose no accessible text. Real Hongguo accounts, OEM variants, device power and ad coverage remain unverified. See the [acceptance guide](TESTING.md). For issues, share only the OS version, steps and expected result. Keep chats, account details, accessibility trees and raw logs private. [MIT license](LICENSE).
