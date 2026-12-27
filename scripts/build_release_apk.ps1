param(
    [switch]$RebuildAar,
    [string]$InitScript = ''
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$ewwoRoot = Split-Path -Parent $root | Join-Path -ChildPath 'EwwoNet'
$ver = (Get-Content (Join-Path $root 'VERSION') -Raw).Trim()
if (-not $ver) { throw 'VERSION file is empty' }

$propsPath = if ($env:EWWONET_KEYSTORE_PROPS) { $env:EWWONET_KEYSTORE_PROPS } else { Join-Path $env:USERPROFILE '.ewwo-keys\keystore.properties' }
if (-not (Test-Path $propsPath)) {
    throw "Release keystore properties not found at $propsPath"
}

$sdkCandidates = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, 'C:\Android\Sdk', 'C:\android-sdk') | Where-Object { $_ -and (Test-Path (Join-Path $_ 'platforms')) }
$sdk = $sdkCandidates | Select-Object -First 1
if (-not $sdk) { throw 'Android SDK not found.' }

$jdkCandidates = @('C:\Android\jdk-17', (Join-Path $env:USERPROFILE 'tools\jdk-21'), $env:JAVA_HOME) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
$jdk = $jdkCandidates | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17/21 not found.' }

$ndkItem = Get-ChildItem (Join-Path $sdk 'ndk') -Directory | Sort-Object Name -Descending | Select-Object -First 1
$btItem = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Where-Object { $_.Name -match '^35\.' } | Sort-Object Name -Descending | Select-Object -First 1
if (-not $btItem) { $btItem = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Select-Object -First 1 }
$buildTools = $btItem.FullName

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:ANDROID_NDK_HOME = $ndkItem.FullName
$env:PATH = "$jdk\bin;$sdk\platform-tools;$buildTools;$env:PATH"

$assetsDataDir = Join-Path $root 'app\src\main\assets\data'
New-Item -ItemType Directory -Force -Path $assetsDataDir | Out-Null
Get-ChildItem (Join-Path $ewwoRoot 'data') -Filter '*.json' | ForEach-Object {
    Copy-Item $_.FullName (Join-Path $assetsDataDir $_.Name) -Force
}

if ($RebuildAar -or -not (Test-Path (Join-Path $root 'app\libs\ewwocore.aar'))) {
    & (Join-Path $PSScriptRoot 'build_aar.ps1')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

$cachedGradle = Get-ChildItem (Join-Path $env:USERPROFILE '.gradle\wrapper\dists') -Recurse -Filter 'gradle.bat' -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1
$gradleCmd = if ($cachedGradle) { $cachedGradle.FullName } else { Join-Path $root 'gradlew.bat' }

Push-Location $root
try {
    $argsList = @('--no-daemon', "-PndkVersion=$($ndkItem.Name)", "-PkeystoreProps=$propsPath")
    if ($InitScript -and (Test-Path $InitScript)) {
        $argsList += @('--init-script', $InitScript)
    }
    $argsList += @('testDebugUnitTest', 'assembleRelease')
    & $gradleCmd @argsList
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $apkSrc = Join-Path $root 'app\build\outputs\apk\release\app-release.apk'
    if (-not (Test-Path $apkSrc)) { throw "Expected release APK missing: $apkSrc" }
    $distDir = Join-Path $root 'dist'
    New-Item -ItemType Directory -Force -Path $distDir | Out-Null
    $apkDest = Join-Path $distDir ("EwwoNet_v{0}.apk" -f $ver)
    Copy-Item $apkSrc $apkDest -Force

    & (Join-Path $buildTools 'apksigner.bat') verify --print-certs $apkDest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & (Join-Path $buildTools 'aapt2.exe') dump badging $apkDest | Select-String -Pattern '^(package:|sdkVersion:|targetSdkVersion:|native-code:)' | ForEach-Object { $_.Line }

    $item = Get-Item $apkDest
    $sha = (Get-FileHash $apkDest -Algorithm SHA256).Hash.ToLowerInvariant()
    Write-Output ("DONE RELEASE APK: {0} | bytes={1} | sha256={2}" -f $item.FullName, $item.Length, $sha)
} finally {
    Pop-Location
}
