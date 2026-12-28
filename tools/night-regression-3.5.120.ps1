param(
    [string]$Serial = '2020ba9a',
    [string]$Apk = 'D:\work\virtual\build-35120\app\outputs\apk\debug\app-debug.apk',
    [string]$OutDir = 'D:\work\virtual\artifacts\night-3.5.120',
    [switch]$SkipInstall,
    [switch]$CollectOnly
)
# 3.5.120 夜间真机预检/安装/启动/采集脚本（五号机上线后执行一次；不会阻塞等待设备）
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
$info += (& $adb -s $Serial shell dumpsys package com.agentos.vmprobe | Select-String 'versionName=|versionCode=|POST_NOTIFICATIONS|CHANGE_WIFI_STATE|FOREGROUND_SERVICE' | Out-String)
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

# 3) foreground-service / notification / wake-lock snapshots
& $adb -s $Serial shell dumpsys activity services com.agentos.vmprobe | Set-Content -Path (Join-Path $OutDir 'dumpsys-services-01.txt') -Encoding UTF8
& $adb -s $Serial shell dumpsys notification --noredact | Set-Content -Path (Join-Path $OutDir 'dumpsys-notification-01.txt') -Encoding UTF8
& $adb -s $Serial shell dumpsys power | Set-Content -Path (Join-Path $OutDir 'dumpsys-power-01.txt') -Encoding UTF8
& $adb -s $Serial shell dumpsys wifi | Set-Content -Path (Join-Path $OutDir 'dumpsys-wifi-01.txt') -Encoding UTF8
& $adb -s $Serial shell 'cat /proc/net/tcp' | Set-Content -Path (Join-Path $OutDir 'netstat-01.txt') -Encoding UTF8
Write-Host '[OK] dumpsys snapshots'

# 4) logcat evidence
$logPath = Join-Path $OutDir 'logcat-01-startup.txt'
$lc = & $adb -s $Serial logcat -d -v time
$lc | Set-Content -Path $logPath -Encoding UTF8
Write-Host "[OK] logcat -> $logPath"
$sync = $lc | Select-String -Pattern 'CastService|CastProxy|DlnaSender|SiteView|CastReceiver|CastReceiverPlayer|DashMediaSource|dplayer-sync|natural end|auto-next|next_fail|low-battery|notification|manual next|LanCastBridge|LanPortal|castmedia'
if ($sync) {
    Write-Host '--- cast/dplayer log lines (tail) ---'
    $sync | Select-Object -Last 12 | ForEach-Object { Write-Host $_.Line }
} else {
    Write-Host '[INFO] no cast/dplayer log lines yet (open maccms service detail or player page first)'
}

# 5) persist a copy of PC mock logs when available (for pairing with phone log)
$dmr = 'D:\work\virtual\artifacts\cast111-test\dmr.log'
$origin = 'D:\work\virtual\artifacts\cast111-test\origin.log'
if (Test-Path $dmr) { Copy-Item $dmr (Join-Path $OutDir 'dmr.log') -Force; Write-Host '[OK] copied dmr.log' }
if (Test-Path $origin) { Copy-Item $origin (Join-Path $OutDir 'origin.log') -Force }

Write-Host ''
Write-Host 'NEXT: follow tools\night-regression-3.5.120.md sections 2-10:'
Write-Host '  2) 3.5.120: LanPortal playlist cast auto-next (lastEnd/path/playlistIndex/udn status, seq/list/one/shuffle, last episode stop, autoNext off, manual/low-battery/interrupted/failed no auto-next, refresh restore, page-closed limitation)'
Write-Host '  3) 3.5.119: /api/cast/control pause/resume/toggle/seek/volume/mute, /api/cast/status full fields; preview panel progress(throttled seek)/duration/pause/resume/stop/volume/mute/switch device, page refresh restore panel, local video paused & play() blocked, stop restores local; image page status/stop/switch only; receiver 1.0.4 animated GIF (Android 9+) + OK/DPAD_CENTER fit toggle OSD + all image formats/bad.jpg; maccms session control/stop 409 + token access regression; volume RenderingControl compatibility'
Write-Host '  4) 3.5.118: LanPortal shared-folder preview page cast card -> device list -> video/audio/images to receiver 1.0.4 -> /api/cast/status poll -> stop/token 404; token endpoint HEAD/Range/206 + wrong token/other file/traversal denied; maccms session conflict 409; direct-mode low battery stop + block; real-device MainActivity Host & mobile/desktop browser UI'
Write-Host '  5) 3.5.117: notification pause/resume/next/stop(real clicks, last episode hides next, content click returns SiteView, notification gone on end); low battery stops cast + releases locks + dialog progress kept, cast blocked while low, manual recast OK; MainActivity.triggerLowBattery real-device path'
Write-Host '  6) 3.5.116: auto-next MP4/HLS to last episode nonext hint; toggle off completed; manual next; manual stop & remote early stop no auto-next; hang timeout/nofn fallback'
Write-Host '  7) 3.5.115: DASH via proxy + subtitles/audio; BaseURL/SegmentList mock; TV UI; standard MKV; stop'
Write-Host '  8) 3.5.114: foreground FGS mediaPlayback, Home/screen-off survival, notification/panel/exit cleanup, diagnostic 3.5.120 + copy'
Write-Host '  9) retained 3.5.113 checks: maccms dplayer sync, last device, HLS/MP4 cast, failure fallback, GENA fallback, FLV'
Write-Host "Evidence dir: $OutDir"
exit 0
