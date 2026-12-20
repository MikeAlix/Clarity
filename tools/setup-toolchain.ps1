$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root = Split-Path -Parent $PSScriptRoot
$tooling = Join-Path $root '.tooling'
$cache = Join-Path $tooling 'cache'
$sdk = Join-Path $tooling 'android-sdk'
New-Item -ItemType Directory -Force -Path $cache, $sdk | Out-Null

function Get-File([string]$Url, [string]$OutFile) {
    if (Test-Path $OutFile) {
        Write-Host "[skip] $OutFile already downloaded"
        return
    }
    Write-Host "[download] $Url"
    & curl.exe -sS -L --retry 3 --retry-delay 2 -o $OutFile $Url
    if ($LASTEXITCODE -ne 0) { throw "curl failed for $Url (exit $LASTEXITCODE)" }
}

# ---- JDK 17 (Temurin) ----
$jdkDir = Join-Path $tooling 'jdk'
if (-not (Test-Path (Join-Path $jdkDir 'bin\java.exe'))) {
    $jdkZip = Join-Path $cache 'jdk17.zip'
    Get-File 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' $jdkZip
    $jdkTmp = Join-Path $tooling 'jdk.tmp'
    if (Test-Path $jdkTmp) { Remove-Item -Recurse -Force $jdkTmp }
    New-Item -ItemType Directory -Force -Path $jdkTmp | Out-Null
    Write-Host '[extract] JDK'
    & tar.exe -xf $jdkZip -C $jdkTmp
    if ($LASTEXITCODE -ne 0) { throw 'JDK extract failed' }
    $inner = Get-ChildItem $jdkTmp -Directory | Select-Object -First 1
    if (Test-Path $jdkDir) { Remove-Item -Recurse -Force $jdkDir }
    Move-Item $inner.FullName $jdkDir
    Remove-Item -Recurse -Force $jdkTmp
}
$javaHome = $jdkDir
$env:JAVA_HOME = $javaHome
$env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
Write-Host '[ok] JDK ready'
$oldErrorAction = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& (Join-Path $javaHome 'bin\java.exe') -version 2>&1 | ForEach-Object { Write-Host "  $_" }
$ErrorActionPreference = $oldErrorAction

# ---- Android command line tools ----
$sdkmanager = Join-Path $sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
if (-not (Test-Path $sdkmanager)) {
    $cmdZip = Join-Path $cache 'commandlinetools.zip'
    Get-File 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' $cmdZip
    $cmdTmp = Join-Path $sdk 'cmdline-tools.tmp'
    if (Test-Path $cmdTmp) { Remove-Item -Recurse -Force $cmdTmp }
    New-Item -ItemType Directory -Force -Path $cmdTmp | Out-Null
    Write-Host '[extract] Android cmdline-tools'
    & tar.exe -xf $cmdZip -C $cmdTmp
    if ($LASTEXITCODE -ne 0) { throw 'cmdline-tools extract failed' }
    $inner = Get-ChildItem $cmdTmp -Directory | Select-Object -First 1
    $latestDir = Join-Path $sdk 'cmdline-tools\latest'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $latestDir) | Out-Null
    if (Test-Path $latestDir) { Remove-Item -Recurse -Force $latestDir }
    Move-Item $inner.FullName $latestDir
    Remove-Item -Recurse -Force $cmdTmp
}
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk

# ---- SDK packages ----
$needPlatform = -not (Test-Path (Join-Path $sdk 'platforms\android-35\android.jar'))
$needBuildTools = -not (Test-Path (Join-Path $sdk 'build-tools\35.0.0\aapt2.exe'))
if ($needPlatform -or $needBuildTools) {
    Write-Host '[sdk] accepting licenses'
    $yes = ("y`n" * 60)
    $yes | & $sdkmanager "--sdk_root=$sdk" --licenses *> (Join-Path $tooling 'licenses.log')
    Write-Host '[sdk] installing platforms;android-35, build-tools;35.0.0, platform-tools'
    & $sdkmanager "--sdk_root=$sdk" 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools' *> (Join-Path $tooling 'sdk-install.log')
    if ($LASTEXITCODE -ne 0) {
        Get-Content (Join-Path $tooling 'sdk-install.log') -Tail 40
        throw "sdkmanager install failed (exit $LASTEXITCODE)"
    }
}
Write-Host '[ok] SDK ready'

# ---- Gradle 8.9 ----
$gradleDir = Join-Path $tooling 'gradle-8.9'
if (-not (Test-Path (Join-Path $gradleDir 'bin\gradle.bat'))) {
    $gradleZip = Join-Path $cache 'gradle-8.9-bin.zip'
    Get-File 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' $gradleZip
    $gradleTmp = Join-Path $tooling 'gradle.tmp'
    if (Test-Path $gradleTmp) { Remove-Item -Recurse -Force $gradleTmp }
    New-Item -ItemType Directory -Force -Path $gradleTmp | Out-Null
    Write-Host '[extract] Gradle'
    & tar.exe -xf $gradleZip -C $gradleTmp
    if ($LASTEXITCODE -ne 0) { throw 'Gradle extract failed' }
    $inner = Get-ChildItem $gradleTmp -Directory | Select-Object -First 1
    if (Test-Path $gradleDir) { Remove-Item -Recurse -Force $gradleDir }
    Move-Item $inner.FullName $gradleDir
    Remove-Item -Recurse -Force $gradleTmp
}
Write-Host '[ok] Gradle ready'

Set-Content -Path (Join-Path $tooling 'env.txt') -Encoding ASCII -Value @(
    "JAVA_HOME=$javaHome",
    "ANDROID_HOME=$sdk",
    "GRADLE=$gradleDir\bin\gradle.bat"
)
Write-Host 'TOOLCHAIN_READY'
