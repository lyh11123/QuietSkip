# 来源与许可 / Sources and licenses

- `Build.ps1`、`Prepare-Tools.ps1`、`Verify.ps1`、`Test-Android.ps1`、`test/android/pom.xml`、`tools/SignApk.java` 和持续集成流程使用或改编了 [PointRunner 的 Android 构建工具](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android)。版权归 lyh11123（2026），按 [MIT](LICENSE) 保留原文。更改包括独立签名、输出文件和测试目录。
- Build and signing scripts and the Robolectric workflow reuse or adapt [PointRunner's Android tools](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android), copyright 2026 lyh11123, under the [MIT License](LICENSE). Changes include separate signing, outputs and test locations.
- [LiTiaotiao](https://github.com/rongzhiy/LiTiaotiao) 仅为需求参考。未导入其规则或代码。 / Product reference only. No code or rules imported.

## 平台文档 / API references

- [Android AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)
- [AccessibilityNodeInfo](https://developer.android.com/reference/android/view/accessibility/AccessibilityNodeInfo)
- [Package visibility](https://developer.android.com/training/package-visibility/declaring)
- [Android app signing](https://developer.android.com/studio/publish/app-signing)

## 构建与测试 / Build and test dependencies

以下工具仅在开发电脑使用，不打包进 APK。 / The following are host-side tools and are not bundled into the APK.

- [Eclipse Temurin](https://adoptium.net/) · [GPLv2 with Classpath Exception](https://openjdk.org/legal/gplv2+ce.html)
- [Maven](https://maven.apache.org/)、[AAPT2](https://developer.android.com/tools/aapt2)、[D8 / R8](https://r8.googlesource.com/r8/)、[apksig](https://android.googlesource.com/platform/tools/apksig/) · [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0)
- [Robolectric](https://github.com/robolectric/robolectric) · [MIT](https://github.com/robolectric/robolectric/blob/master/LICENSE)
- [Android framework jars](https://source.android.com/docs/setup/about/licenses) · Android Open Source Project
- [JUnit 4](https://github.com/junit-team/junit4) · [EPL-1.0](https://www.eclipse.org/legal/epl-v10.html)
- [actions/checkout](https://github.com/actions/checkout/tree/3d3c42e5aac5ba805825da76410c181273ba90b1) · GitHub and contributors · [MIT](https://github.com/actions/checkout/blob/3d3c42e5aac5ba805825da76410c181273ba90b1/LICENSE)

上述工具仅用于构建或测试，不随安装包分发。主页图片来自本项目运行在空白 [Android-x86](https://www.android-x86.org/) 虚拟机中的界面，虚拟机使用 [QEMU](https://www.qemu.org/)。
These tools are used at build or test time and are not shipped inside the APK. The screenshot shows this project running in an isolated Android-x86 guest on QEMU.
