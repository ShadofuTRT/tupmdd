<#
.SYNOPSIS
    Automated memory measurement and 16 KB alignment check script for AndroidMemoryLab.
.DESCRIPTION
    1. Reads Android device info, OS version, total RAM, and PAGE_SIZE.
    2. Runs optional zipalign -c -P 16 verification on the built APK.
    3. Samples VmRSS, RssAnon, VmSwap, and RssFile for N runs and prints median (min-max).
.EXAMPLE
    .\scripts\run_benchmark.ps1 -PackageName "g16.memorylab.debug" -Runs 5
#>
param(
    [string]$PackageName = "g16.memorylab.debug",
    [int]$Runs = 5,
    [int]$DelaySeconds = 2,
    [string]$ApkPath = ".\app\build\outputs\apk\debug\app-debug.apk"
)

$ErrorActionPreference = "Stop"

function Get-Median {
    param([double[]]$Values)
    if ($Values.Count -eq 0) { return 0 }
    $sorted = $Values | Sort-Object
    $mid = [int][Math]::Floor($sorted.Count / 2)
    if ($sorted.Count % 2 -eq 0) {
        return ($sorted[$mid - 1] + $sorted[$mid]) / 2.0
    }
    return $sorted[$mid]
}

Write-Host "=== 1. DEVICE INFO ===" -ForegroundColor Cyan
adb devices
$androidVer = (adb shell getprop ro.build.version.release).Trim()
$sdkVer = (adb shell getprop ro.build.version.sdk).Trim()
$model = (adb shell getprop ro.product.model).Trim()
$pageSize = (adb shell getconf PAGE_SIZE).Trim()
$memTotal = (adb shell "grep MemTotal /proc/meminfo").Trim()
Write-Host "Device: $model | Android $androidVer (API $sdkVer) | PAGE_SIZE = $pageSize bytes"
Write-Host "RAM: $memTotal"

Write-Host "`n=== 2. 16 KB APK ALIGNMENT CHECK ===" -ForegroundColor Cyan
if (Test-Path $ApkPath) {
    $apkMb = [Math]::Round((Get-Item $ApkPath).Length / 1MB, 2)
    Write-Host "APK: $ApkPath ($apkMb MB)"
    $zipalign = Get-Command zipalign -ErrorAction SilentlyContinue
    if ($zipalign) {
        zipalign -c -P 16 -v 4 $ApkPath | Select-String -Pattern "Verification|libmemorylab_native"
    } else {
        Write-Host "  (zipalign not found in PATH; add Android SDK build-tools to run it)" -ForegroundColor Yellow
    }
} else {
    Write-Host "APK not found at $ApkPath (Run/Build in Android Studio first)" -ForegroundColor Yellow
}

Write-Host "`n=== 3. SAMPLING /proc/<PID>/status ($Runs RUNS) FOR $PackageName ===" -ForegroundColor Cyan
$vmRssList = @()
$rssAnonList = @()
$vmSwapList = @()
$rssFileList = @()

for ($i = 1; $i -le $Runs; $i++) {
    $pidRaw = (adb shell pidof -s $PackageName).Trim()
    if (-not $pidRaw) {
        throw "App $PackageName is not running. Open the app/Lab first and retry."
    }
    $status = (adb shell "cat /proc/$pidRaw/status") -join "`n"
    $rssKb = if ($status -match "VmRSS:\s+(\d+)") { [double]$matches[1] } else { 0 }
    $anonKb = if ($status -match "RssAnon:\s+(\d+)") { [double]$matches[1] } else { 0 }
    $swapKb = if ($status -match "VmSwap:\s+(\d+)") { [double]$matches[1] } else { 0 }
    $fileKb = if ($status -match "RssFile:\s+(\d+)") { [double]$matches[1] } else { 0 }

    $vmRssList += [Math]::Round($rssKb / 1024, 2)
    $rssAnonList += [Math]::Round($anonKb / 1024, 2)
    $vmSwapList += [Math]::Round($swapKb / 1024, 2)
    $rssFileList += [Math]::Round($fileKb / 1024, 2)

    Write-Host ("  Run {0}: VmRSS={1:N1} MB | RssAnon={2:N1} MB | VmSwap={3:N1} MB | RssFile={4:N1} MB" -f $i, ($rssKb / 1024), ($anonKb / 1024), ($swapKb / 1024), ($fileKb / 1024))
    if ($i -lt $Runs) { Start-Sleep -Seconds $DelaySeconds }
}

$medRss = Get-Median $vmRssList
$medAnon = Get-Median $rssAnonList
$medSwap = Get-Median $vmSwapList
$medFile = Get-Median $rssFileList

Write-Host "`n=== MEDIAN (MIN - MAX) ===" -ForegroundColor Green
Write-Host ("VmRSS           : {0:N1} MB ({1:N1}-{2:N1})" -f $medRss, ($vmRssList | Measure-Object -Minimum).Minimum, ($vmRssList | Measure-Object -Maximum).Maximum)
Write-Host ("RssAnon         : {0:N1} MB ({1:N1}-{2:N1})" -f $medAnon, ($rssAnonList | Measure-Object -Minimum).Minimum, ($rssAnonList | Measure-Object -Maximum).Maximum)
Write-Host ("VmSwap          : {0:N1} MB ({1:N1}-{2:N1})" -f $medSwap, ($vmSwapList | Measure-Object -Minimum).Minimum, ($vmSwapList | Measure-Object -Maximum).Maximum)
Write-Host ("RssAnon+VmSwap  : {0:N1} MB" -f ($medAnon + $medSwap))
Write-Host ("RssFile         : {0:N1} MB ({1:N1}-{2:N1})" -f $medFile, ($rssFileList | Measure-Object -Minimum).Minimum, ($rssFileList | Measure-Object -Maximum).Maximum)

Write-Host "`n=== 4. EXTRA INFO (OOM SCORE & DMA-BUF) ===" -ForegroundColor Cyan
$pidLast = (adb shell pidof -s $PackageName).Trim()
$prevPref = $ErrorActionPreference
$ErrorActionPreference = "Continue"
try {
    $oom = adb shell "cat /proc/$pidLast/oom_score_adj" 2>$null
    if ($LASTEXITCODE -eq 0 -and $oom) {
        Write-Host "oom_score_adj: $oom"
    } else {
        Write-Host "oom_score_adj: (unreadable on unrooted device)" -ForegroundColor Yellow
    }
} catch {
    Write-Host "oom_score_adj: (unreadable on unrooted device)" -ForegroundColor Yellow
} finally {
    $ErrorActionPreference = $prevPref
}
Write-Host "Hint for Lab 2 DMA-BUF check: adb root; adb shell dmabuf_dump -b"
Write-Host "Hint for Lab 4 kill test: adb shell am kill $PackageName"
Write-Host "Hint for Android 17 Memory Limiter: adb shell am memory-limiter status"
