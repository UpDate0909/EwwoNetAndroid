$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$goDir = Join-Path $root 'go'
$libsDir = Join-Path $root 'app\libs'
$aarOut = Join-Path $libsDir 'ewwocore.aar'

New-Item -ItemType Directory -Force -Path $libsDir | Out-Null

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

$gopath = (go env GOPATH).Trim()
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:ANDROID_NDK_HOME = $ndk
$env:PATH = "$jdk\bin;$sdk\cmdline-tools\latest\bin;$sdk\platform-tools;$gopath\bin;$env:PATH"

Write-Output "Using SDK=$sdk | NDK=$($ndkItem.Name) | JDK=$jdk"

Push-Location $goDir
try {
    Write-Output '[1/2] Syncing Go modules and running mobilecore tests...'
    $mobileVerDir = Get-ChildItem (Join-Path (go env GOMODCACHE).Trim() 'golang.org\x') -Filter 'mobile@*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    go mod tidy
    if ($mobileVerDir) {
        $mobileVer = $mobileVerDir.Name -replace '^mobile@', ''
        $origProxy = $env:GOPROXY
        $env:GOPROXY = 'off'
        go get ("golang.org/x/mobile/bind@" + $mobileVer)
        if ($LASTEXITCODE -ne 0) {
            $env:GOPROXY = $origProxy
            go get golang.org/x/mobile/bind
        }
        $env:GOPROXY = $origProxy
    } else {
        go get golang.org/x/mobile/bind
    }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    go vet ./...
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    go test -count=1 ./mobilecore/...
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Output '[2/2] Building universal ewwocore.aar (arm64, arm, amd64)...'
    & "$gopath\bin\gomobile.exe" bind -v -androidapi 24 -target="android/arm64,android/arm,android/amd64" -ldflags="-s -w" -o $aarOut ./mobilecore
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $item = Get-Item $aarOut
    $sha = (Get-FileHash $aarOut -Algorithm SHA256).Hash
    Write-Output ("BUILT AAR: {0} ({1} bytes) SHA256={2}" -f $item.FullName, $item.Length, $sha)
} finally {
    Pop-Location
}
