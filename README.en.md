# QuietSkip · 轻跳

[简体中文](README.md) · [Download](https://github.com/lyh11123/QuietSkip/releases) · [Build](BUILD.md) · [Sources and licenses](THIRD_PARTY_NOTICES.md)

QuietSkip is an offline, opt-in Android helper for splash ads and optional in-feed ads. Start in observation mode to see whether it can identify a skip button without pressing it. No manual coordinates, rule imports or subscriptions are required.

**Android 8.0 or newer. Chinese interface. Preview release.** The initial list is empty, automation is off, and observation mode is selected.

> **Design credit**
>
> [LiTiaotiao (李跳跳)](https://github.com/rongzhiy/LiTiaotiao), documented in rongzhiy’s guide, inspired QuietSkip’s splash-ad feature. QuietSkip uses its own matching logic and includes no LiTiaotiao code, rules or APKs. See [Sources and licenses](THIRD_PARTY_NOTICES.md).

## First run

<img src="docs/start.png" width="284" alt="Initial state with no selected applications and observation enabled">

1. Download `QuietSkip-v0.2.0.apk` from this project's releases. Compare its SHA-256 with `SHA256SUMS.txt`. On Windows run `Get-FileHash .\QuietSkip-v0.2.0.apk -Algorithm SHA256`.
2. Tap **选择应用** to select one non-sensitive, non-system app with a launcher entry. Save with **保存并暂停**. Avoid banking, payments, authentication and private messages.
3. Read the disclosure under **无障碍设置**. If you consent, enable the QuietSkip accessibility service in Android settings and return. Respect any restrictions set by your device administrator.
4. Keep **仅观察** on. Tap **开始观察**, go to the launcher, open the chosen app and return. An increase in **观察命中** means a button matched without a click.
5. To enable automatic clicks, turn **仅观察** off and press **开始自动跳过**. Leave QuietSkip in the background. Saving the app list or switching modes pauses it.

Press **暂停轻跳** to pause. Disable the service in Android settings to revoke access. Clear app data to remove saved choices. Statistics are process-local. A sent request does not confirm dismissal.

## Optional drama feed

Choose a single app under **刷剧广告** from the list you already approved. For [Hongguo](https://sj.qq.com/appdetail/com.phoenix.read), check the package name `com.phoenix.read`. Save, start observation again and try an ad. Counts cover both splash and feed matches. Other apps keep splash-only behavior.

1. With a visible **广告** badge the service first tries one explicit, small **跳过广告** or **Skip ad** button at any position.
2. Otherwise a lower **上滑继续看短剧** or **上滑继续观看短剧** prompt and the badge can trigger a single upward gesture in a near-full-screen portrait window on a single display. Avoid touching the screen during the gesture.
3. **自动反馈广告密集** is separately confirmed and off by default. It may submit feedback that affects recommendations. The service opens a dedicated ad menu or a recognized overflow button beside the ad badge. Within 2.4 seconds it requires the **广告反馈** heading and a unique **广告密集** or **广告太密集** action. A mismatched menu may need to be closed manually. Menu requests are limited to one per minute within the process. Reselecting apps clears this consent.

Observation never sends gestures or feedback. Two matching samples are required. After an action the service waits for ordinary content before acting again. Ambiguity and countdowns can block a match. Tested on synthetic screens only. Compatibility with actual Hongguo ads remains unverified.

## Splash limits and privacy

- After a transition to an eligible launcher activity, at most six event-driven checks run within 3.5 seconds. A unique, visible and enabled small clickable control must be in an upper corner and explicitly say **跳过广告** or **Skip ad**. The service rechecks the target and may request one accessibility click.
- Generic Skip, intro skips, close icons, ambiguous labels, complex trees, large buttons and unsupported renderers are left alone. Android events cannot unambiguously identify cold starts. Misses and unintended matches are possible. Pause and deselect an app if anything unexpected happens.
- The service receives window changes while active. Splash checks are brief. The optional feed app is inspected on foreground window, content and scroll events. Gesture capability is used for swipes. Review the [Android accessibility service documentation](https://developer.android.com/guide/topics/ui/accessibility/service) before granting access.
- Local preferences hold selected package names and installation times, feed choice, mode and switch state. Reselect reinstalled apps. No page history, network permission, screenshots, coordinate taps, overlay, analytics, polling or battery exemption. Actual power use and memory vary across devices.
- [Isolated acceptance tests](TESTING.md) · [MIT License](LICENSE). Report reproduction steps without private screenshots, account details or device logs.
