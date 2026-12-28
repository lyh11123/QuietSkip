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
