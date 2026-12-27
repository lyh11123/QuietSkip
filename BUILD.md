# 构建与验证 / Build and verify

以下命令在 Windows x64 仓库根目录运行，支持 PowerShell 5.1 和 7。选择仓库外的独立工具目录，首次运行需要联网。无需克隆或运行其他项目。

Run from the checkout root on Windows x64 using PowerShell 5.1 or 7. Choose a private tools directory outside the checkout. The first run needs internet access. No other project is required.

## 准备缓存与离线验证 / Prepare the cache and verify offline

```powershell
$kit = Join-Path $env:LOCALAPPDATA 'QuietSkip-tools'
.\Verify.ps1 -Tools $kit -PrepareOnly
.\Verify.ps1 -Tools $kit -Offline
```

1. `-PrepareOnly` 下载并核验 JDK 17、Maven、AAPT2、D8、apksig 和 Android 15 类库的 SHA-256。Maven 根据 [测试依赖清单](test/android/pom.xml) 从 Maven Central 与 Google Maven 解析 Robolectric、JUnit 和传递依赖，启用严格校验。此步骤不执行测试、不生成密钥。
2. `-Offline` 使用已填充的目录，运行策略单测、Android 15 框架模拟测试，并分别用两把临时密钥签出应用与测试靶窗。脚本验证两份 APK 的 v2/v3 签名、资源对齐和签名证书差异，结束时清除本次临时文件。它不会生成要安装的正式包。
3. 保留完整的工具目录以便离线重跑。缓存缺少依赖时重新联网执行第一条验证命令。固定工具校验失败时请使用新的空目录。不要同时向同一个缓存写入。

1. `-PrepareOnly` downloads and checks the pinned SHA-256 values for JDK 17, Maven, AAPT2, D8, apksig and the Android 15 framework jar. Maven uses the [test POM](test/android/pom.xml) to resolve Robolectric, JUnit and transitive dependencies from Maven Central and Google Maven with strict checksums. This stage runs no tests and creates no keys.
2. `-Offline` uses the populated directory for policy tests, simulated Android 15 framework tests, and separate builds with two disposable keys. Verification checks both APKs for v2/v3 signatures and resource alignment, confirms distinct signing certificates and removes temporary outputs. For an installable build see [Signing](#签名--signing).
3. Keep the entire tools directory for offline runs. Rerun preparation online for missing dependencies. Use a fresh directory if a pinned tool fails verification. Avoid concurrent writes to the same cache.

### 单项检查 / Individual checks

```powershell
.\Test.ps1 -Tools $kit
.\Test-Android.ps1 -Tools $kit -Offline
```

[GitHub Actions](.github/workflows/android.yml) 在 Windows 上用独立缓存执行两阶段检查，只有仓库内容读取权限，不上传签名文件或 APK。模拟测试无法确认真机授权、第三方应用兼容性和实际点击效果。

[GitHub Actions](.github/workflows/android.yml) runs both stages on Windows with a fresh cache, read-only contents permission and no key or APK uploads. Simulated tests do not verify physical-device permissions, compatibility with third-party apps or actual click delivery.

工具脚本和测试依赖清单改编自 [PointRunner Android 工具](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android)，保留 [MIT 许可](LICENSE)及[来源与署名](THIRD_PARTY_NOTICES.md)。

Build scripts and the test POM adapt [PointRunner Android tooling](https://github.com/lyh11123/PointRunner/tree/0546b76238008044b3b07319b0799a6df28db78d/android). See the [MIT License](LICENSE) and [source credits](THIRD_PARTY_NOTICES.md).

## 签名 / Signing

第一次构建创建自己的密钥，妥善保管并在升级时复用。密码不写入代码、历史或仓库。 / Generate a private signing key once and keep it for updates. Never store passwords in code, shell history or Git.

```powershell
$store = Join-Path $env:LOCALAPPDATA 'QuietSkip-personal.p12'
$secret = Read-Host 'Keystore password' -AsSecureString
$env:QUIETSKIP_STORE_PASS = [Net.NetworkCredential]::new('local',$secret).Password
try {
    if (!(Test-Path -LiteralPath $store)) {
        & "$kit\jdk\bin\keytool.exe" -genkeypair -storetype PKCS12 -keystore $store `
          -alias quietskip -keyalg RSA -keysize 3072 -validity 12500 -dname 'CN=QuietSkip' `
          -storepass:env QUIETSKIP_STORE_PASS -keypass:env QUIETSKIP_STORE_PASS
        if ($LASTEXITCODE) { throw 'Signing key generation failed' }
    }
    .\Build.ps1 -Tools $kit -Store $store
} finally {
    $env:QUIETSKIP_STORE_PASS = $null
}
Get-FileHash -Algorithm SHA256 -LiteralPath .\build\QuietSkip.apk
```

产物为 `build/QuietSkip.apk`，仅包含应用代码和资源。测试靶窗单独运行 `Build.ps1 -Fixture` 加上述两个参数，使用独立的测试密钥，输出 `build/Fixture.apk`。只在隔离测试设备上使用靶窗。 / The installable app is `build/QuietSkip.apk`. Build the test fixture separately with `-Fixture` and the same two parameters but a separate test key. Use `build/Fixture.apk` only on an isolated test device.
