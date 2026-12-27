# QuietSkip · 轻跳

[简体中文](README.md) · [Download](https://github.com/lyh11123/QuietSkip/releases) · [Build](BUILD.md) · [Sources and licenses](THIRD_PARTY_NOTICES.md)

QuietSkip is an offline, opt-in Android splash-ad helper. Start in observation mode to see whether it can identify a skip button without pressing it. There are no coordinates, rule imports or subscriptions.

**Android 8.0 or newer. Chinese interface. Preview release.** The initial list is empty, automation is off, and observation mode is selected.

## First run

<img src="docs/start.png" width="284" alt="Initial state with no selected applications and observation enabled">

1. Download `QuietSkip-v0.1.0.apk` from this project's releases. Compare its SHA-256 with `SHA256SUMS.txt`. On Windows run `Get-FileHash .\QuietSkip-v0.1.0.apk -Algorithm SHA256`.
2. Tap **选择应用** to select one non-sensitive, non-system app with a launcher entry. Save with **保存并暂停**. Avoid banking, payments, authentication and private messages.
3. Read the disclosure under **无障碍设置**. If you consent, enable the QuietSkip accessibility service in Android settings and return. Respect any restrictions set by your device administrator.
4. Keep **仅观察** on. Tap **开始观察**, go to the launcher, open the chosen app and return. An increase in **观察命中** means a button matched without a click.
5. To enable automatic clicks, turn **仅观察** off and press **开始自动跳过**. Leave QuietSkip in the background. Saving the app list or switching modes pauses it.

Press **暂停轻跳** to pause. Disable the service in Android settings to revoke access. Clear app data to remove saved choices. Statistics are process-local. A sent request does not confirm dismissal.

## Limits and privacy

- After a transition to an eligible launcher activity, at most six event-driven checks run within 3.5 seconds. A unique, visible and enabled small clickable control must be in an upper corner and explicitly say **跳过广告** or **Skip ad**. The service rechecks the target and may request one accessibility click.
- Generic Skip, intro skips, close icons, ambiguous labels, complex trees, large buttons and unsupported renderers are left alone. Android events cannot unambiguously identify cold starts. Misses and unintended matches are possible. Pause and deselect an app if anything unexpected happens.
- The service receives window changes while active. Only eligible windows are examined during the brief matching period. Review the [Android accessibility service documentation](https://developer.android.com/guide/topics/ui/accessibility/service) before granting access.
- Local preferences hold selected package names and installation times, mode and switch state. Reselect reinstalled apps. No page history, network permission, screenshots, coordinate taps, overlay, analytics, polling or battery exemption. Actual power use and memory vary across devices.
- [Isolated acceptance tests](TESTING.md) · [MIT License](LICENSE). Report reproduction steps without private screenshots, account details or device logs.
