# 来源与许可 / Sources and licenses

## 设计参考 / Design credit

[李跳跳 · rongzhiy/LiTiaotiao](https://github.com/rongzhiy/LiTiaotiao) 收录了使用指南、规则和安装包。轻跳参考了指南介绍的开屏广告跳过方式，独立实现了识别逻辑。该仓库根目录未列出开源许可。轻跳未复制或分发其中的代码、规则或安装包，轻跳的 MIT 许可也不适用于这些材料。

[rongzhiy’s LiTiaotiao collection](https://github.com/rongzhiy/LiTiaotiao) provides a guide, rules and APKs. The splash-ad workflow described in the guide inspired QuietSkip’s independent implementation. The collection lists no open-source license at its root. QuietSkip neither copies nor distributes its code, rules or APKs. QuietSkip’s MIT license does not cover those materials.

## 刷剧场景参考 / Feed scenarios

- [应用宝 · 红果免费短剧](https://sj.qq.com/appdetail/com.phoenix.read) 用于核对应用名称和包名。 / App name and package identification.
- [baidu0013/hongguo-short-drama-gkd](https://github.com/baidu0013/hongguo-short-drama-gkd) 和 [ys8952/gkd-subscription](https://github.com/ys8952/gkd-subscription) 提供上滑提示、倒计时等可见文案的场景线索。参考 [ganlinte/GKD-subscription issue #368](https://github.com/ganlinte/GKD-subscription/issues/368) 中的连续误滑问题设计反例。 / Public wording and reports of unintended scrolling informed the synthetic cases.
- 三点菜单和反馈操作来自使用需求。对照[社区讨论](https://weibo.com/2/detail/5376387984656490)理解反馈文案，真实版本可能变化。没有复制上述项目的脚本、规则、选择器、素材或 APK。 / Menu behavior is based on a user request and anecdotal reports. Wording can vary. No external scripts, rule sets, selectors, assets or APKs were copied.

## v0.3.0 场景核对 / Scenario review

以下资料只用于抽象测试场景和识别容易误触的界面。链接保留原作者及页面所列许可。仓库未复制或分发这些截图、规则、模型或代码。测试页使用独立构建的本地控件。

These public examples informed the failure cases. Their authors retain their rights under the terms at each link. The fixture uses original native controls. No screenshots, rules, models or code from these examples are included.

- [songxialixue/qingtiao #5](https://github.com/songxialixue/qingtiao/issues/5) · 倒计时变化 / Countdown transitions.
- [Lin-arm/GKD_subscription #215](https://github.com/Lin-arm/GKD_subscription/issues/215) · 横屏控件缺失 / Missing controls in landscape.
- [rddmwmddr/android-ad-cleaner #1563](https://github.com/rddmwmddr/android-ad-cleaner/issues/1563) · 菜单遮住播放器 / Menu overlays.
- [TG-Twilight/AWAvenue-Ads-Rule #225](https://github.com/TG-Twilight/AWAvenue-Ads-Rule/issues/225) · [澎湃新闻](https://www.thepaper.cn/newsDetail_forward_34142896) · 摇动、误触风险 / Accidental interactions.
- [madeye/vlm-bench · gt_check.png](https://github.com/madeye/vlm-bench/blob/main/gt_check.png) · 诱导滑动与继续观看的区别 / Distinguishing promotional swipe targets from player controls.
- [rddmwmddr/android-ad-cleaner · store-before.png](https://github.com/rddmwmddr/android-ad-cleaner/blob/main/images/store-before.png) · 安装类按钮干扰 / Install actions competing with other controls.

## v0.4.0 启动、设置与机型指引 / Startup and OEM guides

交互参考 [李跳跳使用介绍](https://www.onemuggle.com/archives/331.html) 及上方的公开指南。厂商入口按公开资料概括，用户需在系统页面确认。以下链接只作为设计或接口参考，未复制页面、图标、规则或第三方实现。各站点保留其内容权利。

The [LiTiaotiao walkthrough](https://www.onemuggle.com/archives/331.html) and public guides informed the settings flow. The paths below vary by firmware. These are references only. No code, screenshots or rules from these pages are bundled. The publishers retain rights to their materials.

- Google Android · [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) · [BOOT_COUNT](https://developer.android.com/reference/android/provider/Settings.Global#BOOT_COUNT) · [Battery settings](https://developer.android.com/reference/android/provider/Settings#ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) · [Background restrictions](https://developer.android.com/topic/performance/background-optimization)
- [OPPO support · ColorOS](https://support.oppo.com/en/answer/?aid=2167255)
- 小米开发者 / Xiaomi · [自启动 / Autostart](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1624) · [电源管理 / Power](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1628)
- [vivo 客服 / Background settings](https://kefu.vivo.com.cn/robot/imgmsgData/2616a9cd7cd64a5083a264d16e5767da/index_1.html)
- [华为消费者业务 / App launch](https://consumer.huawei.com/cn/support/content/zh-cn00410039/)
- [Samsung · Battery optimization](https://www.samsung.com/hk/support/galaxy-battery/optimization/)

## 复用的构建工具 / Reused build tools

- `Build.ps1`、`Prepare-Tools.ps1`、`Verify.ps1`、`Test-Android.ps1`、`test/android/pom.xml`、`tools/SignApk.java` 和持续集成流程使用或改编了 [PointRunner 的 Android 构建工具](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android)。版权归 lyh11123（2026），按 [MIT](LICENSE) 保留原文。更改包括独立签名、输出文件和测试目录。
- Build and signing scripts and the Robolectric workflow reuse or adapt [PointRunner's Android tools](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android), copyright 2026 lyh11123, under the [MIT License](LICENSE). Changes include separate signing, outputs and test locations.

## 平台文档 / API references

- [Android AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)
- [AccessibilityServiceInfo](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo)
- [Android accessibility guidance](https://developer.android.com/guide/topics/ui/accessibility/apps)
- [AccessibilityNodeInfo](https://developer.android.com/reference/android/view/accessibility/AccessibilityNodeInfo)
- [Package visibility](https://developer.android.com/training/package-visibility/declaring)
- [Android app signing](https://developer.android.com/studio/publish/app-signing)

## 构建与测试 / Build and test dependencies

以下工具仅在开发电脑使用，不打包进 APK。 / The following are host-side tools and are not bundled into the APK.

- [Eclipse Temurin](https://adoptium.net/) · [GPLv2 with Classpath Exception](https://github.com/openjdk/jdk17u/blob/master/LICENSE)
- [Maven](https://maven.apache.org/)、[AAPT2](https://developer.android.com/tools/aapt2)、[apksig](https://android.googlesource.com/platform/tools/apksig/) · [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0)
- [D8 / R8](https://r8.googlesource.com/r8/) · The R8 project authors · [BSD-3-Clause](https://r8.googlesource.com/r8/+/refs/heads/main/LICENSE)
- [Robolectric](https://github.com/robolectric/robolectric) · [MIT](https://github.com/robolectric/robolectric/blob/master/LICENSE)
- [Android framework jars](https://source.android.com/docs/setup/about/licenses) · Android Open Source Project
- [JUnit 4](https://github.com/junit-team/junit4) · [EPL-1.0](https://www.eclipse.org/legal/epl-v10.html)
- [actions/checkout](https://github.com/actions/checkout/tree/3d3c42e5aac5ba805825da76410c181273ba90b1) · GitHub and contributors · [MIT](https://github.com/actions/checkout/blob/3d3c42e5aac5ba805825da76410c181273ba90b1/LICENSE)

上述工具仅用于构建或测试，不随安装包分发。主页图片来自本项目运行在空白 [Android-x86](https://www.android-x86.org/) 虚拟机中的界面，虚拟机使用 [QEMU](https://www.qemu.org/)。
These tools are used at build or test time and are not shipped inside the APK. The screenshots show this project running in an isolated Android-x86 guest on QEMU.
