# 轻跳验收 / QuietSkip acceptance tests

在专用、可丢弃、未登录账号的 Android 模拟器中进行。测试页使用合成内容，分别记录收到的点击和上滑。请勿在日用设备上安装测试应用。

Use a disposable Android emulator without accounts. The independent fixture shows synthetic content and counts delivered clicks and upward swipes separately. Do not install it on your personal phone.

1. 按 [BUILD.md](BUILD.md) 用不同密钥构建应用和测试页。仅将两个 APK 安装在隔离模拟器内。选中 **A QuietSkip Test**，手动开启服务。
   Follow [BUILD.md](BUILD.md) to build separately signed APKs. Install both on the emulator only. Select **A QuietSkip Test** and enable the service.
2. 先「开始观察」，再回桌面，启动测试页。应显示 **Clicks 0**，返回轻跳查看观察命中。
   Observe first. Go Home, open the fixture and expect **Clicks 0**. Check the observation count in QuietSkip.
3. 关闭「仅观察」，点「开始自动跳过」。每次测试前回桌面并退出上次测试页。使用下表的模式检查。暂停后再次测试，预期全为 0。
   Turn observation off and explicitly start automation. Return Home and stop the fixture between runs. Check the cases below. After pausing, all should yield zero.

```sh
# Use only the serial of your disposable emulator.
adb -s "$EMULATOR" shell input keyevent HOME
adb -s "$EMULATOR" shell am force-stop io.github.lyh11123.skipfixture
adb -s "$EMULATOR" shell am start -n io.github.lyh11123.skipfixture/.ProbeActivity --es mode english
```

## 启动页 / Launch screens

| mode | 场景 / Scenario | 自动模式预期 / Expected clicks |
| --- | --- | --- |
| normal | 跳过广告 | 1 |
| english | Skip ad | 1 |
| generic | 仅「跳过」 / generic skip | 0 |
| middle | 位于中间 / centered | 0 |
| large | 覆盖全屏 / full screen | 0 |
| ambiguous | 两个候选 / two candidates | 0 |
| late | 5 秒后显示 / appears after five seconds | 0 |

等待至少 6 秒再核对 late。可重复切换窗口验证不会重复尝试同一已处理窗口。
Wait at least six seconds for the late case. Check returning to a handled window as well.

## 剧集播放中的合成广告 / Synthetic in-feed ads

先在「刷剧广告」中单选测试页。菜单场景另行开启「自动反馈广告密集」。两次菜单测试间隔至少 60 秒，期间应回到普通内容。也要连续运行两次菜单场景，确认第二次不再打开。请在计数完成后再用 UI Automator，部分系统会因此重连无障碍服务。

Select the fixture as the drama feed. Enable the separate feedback option for menu cases. Leave 60 seconds and ordinary content between positive menu cases. Repeat immediately to check suppression. Inspect results before using UI Automator, which can reconnect services on some systems.

将上方命令中的 `english` 换成表中的模式名。每次先显示普通内容，4.5 秒后才展示测试场景，避开启动页检查时段。先在暂停、仅观察、仅启用启动页的状态下分别运行，所有场景均应显示 **Clicks 0** 和 **Swipes 0**。然后只给测试应用开启要验证的功能。下表是对应功能开启时的验收标准。上滑与菜单反馈单独测，未启用的动作应保持 0。

Replace `english` in the command above with a mode below. Each scene appears after 4.5 seconds of ordinary content, outside the launch window. Test paused, observation-only and launch-only states first. All counts must remain zero. Then opt the fixture into the feature under test. The table gives expected results with the corresponding action enabled. Test swipes and menu feedback separately. Disabled actions must stay at zero.

| mode | 测试场景 / Scene | Clicks | Swipes |
| --- | --- | ---: | ---: |
| feed | 广告标记＋右下跳过按钮 / ad marker and bottom-right skip | 1 | 0 |
| feedMiddle | 广告标记＋居中小按钮 / ad marker and small centered skip | 1 | 0 |
| swipe | 广告标记＋上滑继续看短剧 / ad marker and swipe instruction | 0 | 1 |
| noAd | 仅有上滑提示 / swipe instruction without an ad marker | 0 | 0 |
| waiting | 倒计时、广告标记、跳过按钮和上滑提示 / countdown with both actions | 0 | 0 |
| menu | 广告选项 → 广告反馈 → 广告密集 / open ad menu and select frequency reason | 2 | 0 |
| wrongMenu | 广告反馈中只有「不感兴趣」 / menu has an unrelated reason only | 1 | 0 |
| nearMore | 「更多」紧邻广告标记，菜单有「广告密集」 / more button beside ad badge opens matching menu | 2 | 0 |
| farMore | 「更多」与广告标记位于不同角落 / more button in the opposite corner | 0 | 0 |
| repeated | 第一条广告被点击后，间隔 5 秒普通内容再出现另一条 / two ads separated by five seconds of ordinary content after the first click | 2 | 0 |

一般在启动后 8 秒核对，`repeated` 在首次点击后再等至少 8 秒。动作后保留页面数秒，确认数字不再增加。测试期间不要手动点击或划动。上滑计数要求实际收到向上超过或等于 32 dp 且纵向位移大于横向的手势。菜单测试中的第二次点击只操作合成按钮，不发送反馈。最后关闭服务并销毁模拟器。

Check after 8 seconds. For `repeated`, allow at least 8 more seconds after the first click. Leave the final scene visible for several seconds to catch retries. Avoid manual input. The non-scrolling fixture counts only delivered upward strokes of at least 32 dp with greater vertical than horizontal travel. The menu's second click is entirely local and sends no feedback. Disable the service and discard the emulator after testing.

**范围 / Scope**　框架模拟只验证策略与控件行为，不证明真机兼容性、续航或广告覆盖率。
JVM framework tests cannot establish physical-device compatibility, battery impact or ad coverage.

## v0.4.0 复测 / Regression results

本地离线验证通过 79 项识别规则、34 项会话检查和 48 项 Android 框架测试（Robolectric，API 35）。两份 APK 分别校验资源对齐及签名。Android 框架测试使用模拟状态切换系统和开机计数。厂商固件的自启动、被系统回收后的重连、真实短剧广告和功耗需另在真机验证。

Local checks passed for 79 policy cases, 34 session cases and 48 Android tests (Robolectric, API 35). Both APKs were checked for alignment and signing. Framework tests simulate boot counts and device families. No OEM firmware, real ad accounts or power measurements are covered.

### 合成页面补充用例 / Additional fixture cases

先选中测试页。在竖屏和横屏分别执行，等待内容稳定后看测试页上的计数。转屏时若控件消失，应放弃旧操作。只把测试页实际收到的事件计入设备结果。

Run each mode separately in portrait and landscape. Check the receiver after the layout stabilizes. If a control disappears during rotation, no stale action should reach the fixture.

| mode | 检查目标 / Check | 自动模式预期 / Expected |
| --- | --- | --- |
| bottom | 左下角开屏按钮 / Lower-left splash | 1 click |
| testReflowClose | 移动面板的关闭行 / Relocated close row | 1 close |
| testReflowSwipe | 上滑提示变化 / Reflowed swipe prompt | 1 swipe |
| testReflowOverlap | 关闭行与其他按钮重叠 / Overlapping controls | 0 |

### Android 9 模拟器实测 / Android 9 guest

本次用公开发布的同一签名候选包和独立的合成测试页。通过调整显示尺寸模拟两种方向，接收端记录实际操作。下图左侧的竖屏按钮占满整行，右侧的横屏按钮只占侧边栏。两种布局分别收到 1 次关闭，购买、举报和反馈计数均为 0。

The guest ran the signed release candidate and an independent synthetic fixture at two display sizes. The portrait layout used a full-width close row. Landscape moved the row into the right panel. Both recorded one close, zero purchases, zero reports and zero reasons.

| 合成测试 / Synthetic mode | 竖屏 540 × 960 | 横屏 960 × 540 |
| --- | --- | --- |
| testReflowClose | Close 1 | Close 1 |
| testReflowSwipe | Swipes 1 | Swipes 1 |
| testReflowOverlap | 0 | 0 |

<img src="docs/test-portrait.png" width="207" alt="竖屏，关闭一次 / Portrait, one close">　<img src="docs/test-landscape.png" width="495" alt="横屏右侧，关闭一次 / Landscape side panel, one close">

使用 UI Automator 读取界面触发了服务重连。恢复开关关闭时任务暂停，手动授权并再次开始后，同次开机重连可恢复并等待新界面。开机计数分支使用框架测试核对，未在厂商手机上重启测试。

UI Automator caused a service reconnection. The default setting paused the task. After explicit opt-in and a fresh start, a same-boot reconnect restored the mode and waited for a new screen. Boot-count branches were checked in framework tests. No vendor phone was rebooted.

### 真机复查清单 / Device checklist

1. 首次安装，两项恢复均关。选「仅观察」开始，重启后检查仍暂停。Fresh install, both switches off. Start observation and reboot. Expect a paused session.
2. 仅打开开机恢复，重新开始，重启并解锁。系统重连后应仍为观察模式。Repeat with only boot recovery on. Expect observation when Android reconnects the service.
3. 手动暂停，再重启并重连。不应重新开始。Pause manually and repeat. Expect no restart.
4. 切换机型说明，进入两个系统页并返回。记录实际菜单名称、系统版本、是否保留设置。Select the device guide and return from both settings pages. Record the Android version, menu labels and whether the settings persist.
5. 刷剧时分别检查倒计时、旋转、购买按钮遮挡和弹窗。只记录动作种类与次数。Check countdown, rotation, purchase overlap and dialogs. Record only action types and counts.

## v0.3.0 复测 / Regression results

`Verify.ps1` 通过 63 项开屏策略检查、34 项刷剧会话检查、36 个 Android 框架测试。策略检查与框架用例的计量方式不同。Android 9 隔离模拟器接收安装包实际操作，未使用真实账号。下表是同一测试应用在 540 × 960 与 960 × 540 两种方向的结果。用上面的命令替换 `mode`，每次启动等待 8–10 秒。菜单阳性测试之间留足一分钟并返回普通内容。

`Verify.ps1` passed 63 splash policy checks, 34 feed-session checks and 36 Android framework tests. The table shows actions received by the synthetic Android 9 fixture at 540 × 960 and 960 × 540. Use each mode with the command above and allow 8–10 seconds per launch. Space positive menu cases by at least a minute with ordinary content in between. No live accounts were used.

| mode | 场景 / Scenario | 竖屏 / Portrait | 横屏 / Landscape |
| --- | --- | --- | --- |
| testDelay | 先倒计时，1.8 秒后变为可上滑提示 / countdown, then ready | Swipes 1, Early 0 | Swipes 1, Early 0 |
| testWait | 倒计时不结束 / frozen timer | 0 | 0 |
| testSheet | 已有反馈面板，背景提示可滑 / open sheet above player | Close 1 | Close 1 |
| testNoClose | 只有普通关闭和 × / generic dismiss controls | 0 | 0 |
| testBlock | 购买按钮横跨手势路径 / purchase in the path | 0 | 0 |
| testOrder | 订单确认 / checkout | 0 | 0 |
| testMissing | 没有可识别控件 / no ad nodes | 0 | 0 |
| testOwnDelayedClose | 已授权，打开面板 650 ms 后出现关闭动作 / delayed close with consent | Menu 1, Close 1, Reason 0 | Menu 1, Close 1, Reason 0 |
| testOwn | 已授权，无直接关闭选项，冷却结束 / eligible feedback after cooldown | Menu 1, Reason 1 | Menu 1, Reason 1 |
| testOwn | 冷却中再次尝试 / repeat during cooldown | 0 | 0 |
| testOwnSwap | 带关闭的面板换成反馈页 / replace the close sheet with a reason sheet | Menu 1, Reason 0 | Menu 1, Reason 0 |
| testOwnReplace | 同窗同位置替换控件 / replace nodes but retain labels and positions | Menu 1, Reason 0 | Menu 1, Reason 0 |

所有未列出的动作计数均为零，包括 Buy、Report 和 Other。Clicks 为各按钮点击之和。另在竖屏暂停后复测 testDelay 与 testSheet，点击和上滑均为零。替换测试在打开菜单约 530 毫秒后重建同一窗口中的控件，框架测试另行固定采样顺序。测试页只更新本地计数。真实应用可能不暴露文字控件，纯图片、手势与系统限制仍需手动验证。

All unlisted action counters, including Buy, Report and Other, stayed at zero. Clicks is the sum of received button actions. Paused portrait rechecks of testDelay and testSheet also produced no clicks or swipes. Replacement fixtures rebuild the same window after approximately 530 ms. Framework tests separately enforce the sampling order. The fixture updates local counters only. Real accessibility trees, image-only ads and device-specific behavior still need hands-on verification.
