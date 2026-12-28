param(
    [string]$Serial = '2020ba9a',
    [string]$Apk = 'D:\work\virtual\build-35113\app\outputs\apk\debug\app-debug.apk',
    [string]$OutDir = 'D:\work\virtual\artifacts\night-3.5.113',
    [switch]$SkipInstall,
    [switch]$CollectOnly
)
# 3.5.113 夜间真机预检/安装/启动采集脚本（五号机上线后执行一次；不会阻塞等待设备）
$ErrorActionPreference = 'Continue'
$adb = 'D:\android\sdk\platform-tools\adb.exe'
if (-not (Test-Path $adb)) { Write-Host "ADB not found: $adb"; exit 1 }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$state = (& $adb -s $Serial get-state 2>$null | Out-String).Trim()
if ($state -ne 'device') {
    Write-Host "[SKIP] device $Serial not online (state: $state). Do not block; rerun this script after it is online."
    exit 2
}
Write-Host "[OK] device $Serial online"

& $adb -s $Serial shell input keyevent KEYCODE_WAKEUP | Out-Null
& $adb -s $Serial shell wm dismiss-keyguard | Out-Null

if (-not $CollectOnly) {
    & $adb -s $Serial logcat -c | Out-Null
    if (-not $SkipInstall) {
        Write-Host "[STEP] install $Apk"
        $inst = (& $adb -s $Serial install -r $Apk 2>&1 | Out-String)
        Write-Host $inst.Trim()
        if ($inst -notmatch 'Success') { Write-Host '[FAIL] install did not report Success'; exit 3 }
    }
    Write-Host '[STEP] launch main app'
    $start = (& $adb -s $Serial shell am start -n com.agentos.vmprobe/.MainActivity 2>&1 | Out-String)
    Write-Host $start.Trim()
    Start-Sleep -Seconds 8
} else {
    Write-Host '[STEP] collect-only: not reinstalling/restarting'
}

# 1) device/package info
$info = @()
$info += '== adb devices -l =='
$info += (& $adb devices -l | Out-String)
$info += '== props =='
$info += (& $adb -s $Serial shell 'getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk' | Out-String)
$info += '== package com.agentos.vmprobe =='
$info += (& $adb -s $Serial shell dumpsys package com.agentos.vmprobe | Select-String 'versionName=|versionCode=' | Out-String)
$info += '== package com.agentos.castreceiver =='
$info += (& $adb -s $Serial shell dumpsys package com.agentos.castreceiver | Select-String 'versionName=|versionCode=' | Out-String)
$info | Set-Content -Path (Join-Path $OutDir 'device-info.txt') -Encoding UTF8
Write-Host '[OK] device-info.txt'

# 2) screenshot + UI dump
$shot = Join-Path $OutDir '01-startup.png'
if ($CollectOnly) { $shot = Join-Path $OutDir 'collect-screen.png' }
& $adb -s $Serial shell screencap -p /sdcard/agentos-night-shot.png | Out-Null
& $adb -s $Serial pull /sdcard/agentos-night-shot.png $shot | Out-Null
& $adb -s $Serial shell 'uiautomator dump /sdcard/agentos-night-ui.xml >/dev/null 2>&1'
& $adb -s $Serial pull /sdcard/agentos-night-ui.xml (Join-Path $OutDir 'ui-01-startup.xml') | Out-Null
Write-Host "[OK] screenshot -> $shot"

# 3) logcat evidence
$logPath = Join-Path $OutDir 'logcat-01-startup.txt'
$lc = & $adb -s $Serial logcat -d -v time
$lc | Set-Content -Path $logPath -Encoding UTF8
Write-Host "[OK] logcat -> $logPath"
$sync = $lc | Select-String -Pattern 'dplayer-sync|dplayer|DlnaSender|SiteView|CastProxy'
if ($sync) {
    Write-Host '--- dplayer/cast related log lines (tail) ---'
    $sync | Select-Object -Last 12 | ForEach-Object { Write-Host $_.Line }
} else {
    Write-Host '[INFO] no dplayer-sync/cast log lines yet (open maccms service detail or player page first)'
}

# 4) persist a copy of PC mock log when available (for pairing with phone log)
$dmr = 'D:\work\virtual\artifacts\cast111-test\dmr.log'
$origin = 'D:\work\virtual\artifacts\cast111-test\origin.log'
if (Test-Path $dmr) { Copy-Item $dmr (Join-Path $OutDir 'dmr.log') -Force; Write-Host '[OK] copied dmr.log' }
if (Test-Path $origin) { Copy-Item $origin (Join-Path $OutDir 'origin.log') -Force }

Write-Host ''
Write-Host 'NEXT: follow tools\night-regression-3.5.113.md sections 2-6:'
Write-Host '  2) maccms service detail (port 8091) check "播放页投屏脚本" card + sync/rollback'
Write-Host '  3) real player page: cast -> PC-Mock-DMR -> stop -> dialog shows last device pinned/default'
Write-Host '  4) HLS/MP4 cast, pause/resume/seek/stop, failure fallback keeps progress, exit cleanup'
Write-Host '  5) GENA weird dialect / CAST_NO_EVENT_SUB / CAST_GENA_REJECT fallback checks'
Write-Host '  6) FLV verified on receiver; MKV record result only (known limited compatibility)'
Write-Host "Evidence dir: $OutDir"
exit 0