#Requires -Version 5.1
<#
.SYNOPSIS
Run Android tests and verify both APKs with disposable, independent keys.
#>
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Tools, [switch]$Offline, [switch]$PrepareOnly)
$ErrorActionPreference = 'Stop'

function Get-VerifiedSigner([string[]]$BuildOutput) {
    # SignApk prints this digest only after validating the APK against its key.
    $verified = @($BuildOutput | Select-String -Pattern '^Verified v2/v3, aligned resources\. Signer SHA-256 ([A-Fa-f0-9]{64})$')
    if ($verified.Count -ne 1) { throw 'Expected exactly one verified APK signature.' }
    return $verified[0].Matches[0].Groups[1].Value
}

$previousPassword = $env:QUIETSKIP_STORE_PASS
try {
    $env:QUIETSKIP_STORE_PASS = $null
    & "$PSScriptRoot\Prepare-Tools.ps1" -Tools $Tools -Offline:$Offline
    $jdk = Join-Path (Resolve-Path -LiteralPath $Tools).ProviderPath 'jdk'

    # Keep the keystores and APKs outside both the checkout and the tools cache.
    $temp = (Get-Item -LiteralPath ([IO.Path]::GetTempPath())).FullName
    $name = 'QuietSkip-verify-' + [guid]::NewGuid().ToString('N')
    $out = New-Item -Path (Join-Path $temp $name) -ItemType Directory
    try {
        if ($PrepareOnly) {
            & "$PSScriptRoot\Test-Android.ps1" -Tools $Tools -Offline:$Offline -OutDir $out.FullName -PrepareOnly
            return
        }
        & "$PSScriptRoot\Test.ps1" -Tools $Tools -OutDir $out.FullName
        & "$PSScriptRoot\Test-Android.ps1" -Tools $Tools -Offline:$Offline -OutDir $out.FullName
        $appSigner = $null
        foreach ($target in 'App','Fixture') {
            Write-Host "Building and verifying $target"
            $store = Join-Path $out.FullName "$target.p12"
            $bytes = New-Object byte[] 32
            $random = [Security.Cryptography.RandomNumberGenerator]::Create()
            try {
                $random.GetBytes($bytes)
                $env:QUIETSKIP_STORE_PASS = [Convert]::ToBase64String($bytes)
                & "$jdk\bin\keytool.exe" '-J-Duser.language=en' -genkeypair -alias quietskip -keystore $store `
                    -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 1 `
                    -dname "CN=QuietSkip CI $target" -storepass:env QUIETSKIP_STORE_PASS
                if ($LASTEXITCODE) { throw "Cannot generate temporary key for $target" }
                $report = @(& "$PSScriptRoot\Build.ps1" -Tools $Tools -Fixture:($target -eq 'Fixture') -Store $store -OutDir $out.FullName)
                $signer = Get-VerifiedSigner $report
                if ($target -eq 'App') { $appSigner = $signer }
                elseif ($appSigner -eq $signer) { throw 'App and fixture must use different keys.' }
                Write-Host "$target verified with v2/v3 and aligned resources."
            } finally {
                $env:QUIETSKIP_STORE_PASS = $null
                $random.Dispose()
            }
        }
    } finally {
        $work = Get-Item -LiteralPath $out.FullName -Force
        if ($work.FullName -eq (Join-Path $temp $name) -and $work.Parent.FullName -eq $temp.TrimEnd([IO.Path]::DirectorySeparatorChar) -and
            $work.Name -match '^QuietSkip-verify-[0-9a-f]{32}$' -and
            !($work.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
            Remove-Item -LiteralPath $work.FullName -Recurse -Force
        }
    }
} finally {
    $env:QUIETSKIP_STORE_PASS = $previousPassword
}
