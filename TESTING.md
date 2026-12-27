# 轻跳验收 / QuietSkip acceptance tests

在专用、可丢弃、未登录账号的 Android 模拟器中进行。测试程序只显示模拟按钮和实际点击次数。请勿在日用设备上安装测试应用。

Use a disposable Android emulator without accounts. The independent fixture displays a synthetic button and counts actual clicks. Do not install the fixture on your personal phone.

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

| mode | 场景 / Scenario | 自动模式预期 / Expected clicks |
| --- | --- | --- |
| normal | 跳过广告 | 1 |
| english | Skip ad | 1 |
| generic | 仅「跳过」 / generic skip | 0 |
| middle | 位于中间 / centered | 0 |
| large | 覆盖全屏 / full screen | 0 |
| ambiguous | 两个候选 / two candidates | 0 |
| late | 5 秒后显示 / appears after five seconds | 0 |

等待至少 6 秒再核对 late。可重复切换窗口验证不会重复尝试同一已处理窗口。测试完成后关闭服务并销毁模拟器。
Wait at least six seconds for the late case. Check returning to a handled window as well. Disable the service and discard the emulator after the run.

**范围 / Scope**　框架模拟只验证策略与控件行为，不证明真机兼容性、续航或广告覆盖率。
JVM framework tests cannot establish physical-device compatibility, battery impact or ad coverage.
