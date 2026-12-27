param(
    [switch]$RebuildAar
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$ewwoRoot = 'C:\WORKprogect\EwwoNet'
$verFile = Join-Path $root 'VERSION'
$ver = (Get-Content $verFile -Raw).Trim()
if (-not $ver) { $ver = '2.10.264' }

$sdkCandidates = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, 'C:\Android\Sdk', 'C:\android-sdk') | Where-Object { $_ -and (Test-Path (Join-Path $_ 'platforms')) }
$sdk = $sdkCandidates | Select-Object -First 1
if (-not $sdk) { throw 'Android SDK not found. Set ANDROID_HOME or install into C:\android-sdk / C:\Android\Sdk.' }

$jdkCandidates = @('C:\Android\jdk-17', (Join-Path $env:USERPROFILE 'tools\jdk-21'), $env:JAVA_HOME) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
$jdk = $jdkCandidates | Select-Object -First 1
if (-not $jdk) { throw 'JDK 17/21 not found. Set JAVA_HOME.' }

$ndkDir = Join-Path $sdk 'ndk'
if (-not (Test-Path $ndkDir)) { throw "Android NDK directory not found: $ndkDir" }
$ndkItem = Get-ChildItem $ndkDir -Directory | Sort-Object Name -Descending | Select-Object -First 1
if (-not $ndkItem) { throw "No installed NDK versions found under: $ndkDir" }
$ndk = $ndkItem.FullName

$btDir = Join-Path $sdk 'build-tools'
$btItem = Get-ChildItem $btDir -Directory | Where-Object { $_.Name -match '^35\.' } | Sort-Object Name -Descending | Select-Object -First 1
if (-not $btItem) { $btItem = Get-ChildItem $btDir -Directory | Sort-Object Name -Descending | Select-Object -First 1 }
if (-not $btItem) { throw "Android build-tools not found under: $btDir" }
$buildTools = $btItem.FullName

$gradleBat = 'C:\Android\gradle-8.10.2\bin\gradle.bat'
$cachedGradle = Get-ChildItem (Join-Path $env:USERPROFILE '.gradle\wrapper\dists') -Recurse -Filter 'gradle.bat' -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:ANDROID_NDK_HOME = $ndk
$env:PATH = "$jdk\bin;$sdk\cmdline-tools\latest\bin;$sdk\platform-tools;$buildTools;$env:PATH"

Write-Output "Using SDK=$sdk | BuildTools=$($btItem.Name) | NDK=$($ndkItem.Name) | JDK=$jdk"

# Keep local.properties pointing to the active SDK on this machine.
$sdkEscaped = $sdk.Replace('\', '\\')
[System.IO.File]::WriteAllText((Join-Path $root 'local.properties'), "sdk.dir=$sdkEscaped`n", [System.Text.UTF8Encoding]::new($false))

$assetsDataDir = Join-Path $root 'app\src\main\assets\data'
New-Item -ItemType Directory -Force -Path $assetsDataDir | Out-Null
$seedSourceDir = Join-Path $ewwoRoot 'data'
Write-Output '[1/5] Syncing seed data/*.json from EwwoNet...'
Get-ChildItem $seedSourceDir -Filter '*.json' | ForEach-Object {
    Copy-Item $_.FullName (Join-Path $assetsDataDir $_.Name) -Force
}

$aarPath = Join-Path $root 'app\libs\ewwocore.aar'
if ($RebuildAar -or -not (Test-Path $aarPath)) {
    Write-Output '[2/5] Building ewwocore.aar via build_aar.ps1...'
    & (Join-Path $PSScriptRoot 'build_aar.ps1')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} else {
    Write-Output "[2/5] Using existing ewwocore.aar ($((Get-Item $aarPath).Length) bytes)"
}

Push-Location $root
try {
    $gradlew = Join-Path $root 'gradlew.bat'
    $useGradleCmd = $gradlew
    $wrapperCached810 = Get-ChildItem (Join-Path $env:USERPROFILE '.gradle\wrapper\dists\gradle-8.10.2-bin') -Recurse -Filter 'gradle.bat' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($wrapperCached810) {
        Write-Output '[3/5] Using cached Gradle 8.10.2 wrapper...'
    } elseif ($cachedGradle) {
        Write-Output ("[3/5] Using cached system Gradle: {0}" -f $cachedGradle.FullName)
        $useGradleCmd = $cachedGradle.FullName
    } elseif (-not (Test-Path $gradlew) -and (Test-Path $gradleBat)) {
        Write-Output '[3/5] Generating Gradle 8.10.2 wrapper...'
        & $gradleBat wrapper --gradle-version 8.10.2
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } else {
        Write-Output '[3/5] Using existing Gradle wrapper...'
    }

    Write-Output '[4/5] Running JVM unit tests + clean assembleDebug...'
    $apkDir = Join-Path $root 'app\build\outputs\apk'
    if (Test-Path $apkDir) { Remove-Item $apkDir -Recurse -Force }
    & $useGradleCmd --no-daemon "-PndkVersion=$($ndkItem.Name)" testDebugUnitTest assembleDebug
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $apkSrc = Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
    if (-not (Test-Path $apkSrc)) {
        throw "Expected APK missing: $apkSrc"
    }

    $distDir = Join-Path $root 'dist'
    New-Item -ItemType Directory -Force -Path $distDir | Out-Null
    $apkDest = Join-Path $distDir ("EwwoNet_v{0}_debug.apk" -f $ver)
    Copy-Item $apkSrc $apkDest -Force

    Write-Output '[5/5] Verifying APK signature and metadata...'
    & (Join-Path $buildTools 'apksigner.bat') verify --print-certs $apkDest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    & (Join-Path $buildTools 'aapt2.exe') dump badging $apkDest | Select-String -Pattern '^(package:|sdkVersion:|targetSdkVersion:|native-code:|uses-permission:)' | ForEach-Object { $_.Line }

    $item = Get-Item $apkDest
    $sha = (Get-FileHash $apkDest -Algorithm SHA256).Hash.ToLowerInvariant()
    Write-Output ("DONE APK: {0} | bytes={1} | sha256={2}" -f $item.FullName, $item.Length, $sha)
} finally {
    Pop-Location
}
