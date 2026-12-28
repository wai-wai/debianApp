param(
    [string]$Serial = '2020ba9a',
    [string]$Apk = 'D:\work\virtual\build-35125\app\outputs\apk\debug\app-debug.apk',
    [string]$OutDir = 'D:\work\virtual\artifacts\night-3.5.125',
    [switch]$SkipInstall,
    [switch]$CollectOnly
)
# 3.5.125 夜间真机预检/安装/启动/采集脚本（合并 3.5.124 + 3.5.125 待补项；设备离线直接 SKIP，不阻塞）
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
if (Test-Path $Apk) {
    $apkItem = Get-Item $Apk
    $apkHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $Apk).Hash.ToLower()
    Write-Host "[APK] $Apk size=$($apkItem.Length) sha256=$apkHash"
} else {
    Write-Host "[WARN] APK not found: $Apk"
    $apkHash = ''
}

& $adb -s $Serial shell input keyevent KEYCODE_WAKEUP | Out-Null
& $adb -s $Serial shell wm dismiss-keyguard | Out-Null

if (-not $CollectOnly) {
    & $adb -s $Serial logcat -c | Out-Null
    if (-not $SkipInstall) {
        Write-Host "[STEP] install $Apk"
        $inst = (& $adb -s $Serial install -r $Apk 2>&1 | Out-String)
        Write-Host $inst.Trim()
        if ($inst -notmatch 'Success') {
            Write-Host '[ACTION] install did not report Success. For vivo packageinstaller: uiautomator dump + tap 继续安装; for Honor HEY2: risk CheckBox + 继续安装 + password 250601.'
            exit 3
        }
    }
    Write-Host '[STEP] launch main app (if am start reports 4002, tap launcher icon manually)'
    $start = (& $adb -s $Serial shell am start -n com.agentos.vmprobe/.MainActivity 2>&1 | Out-String)
    Write-Host $start.Trim()
    Start-Sleep -Seconds 8
} else {
    Write-Host '[STEP] collect-only: not reinstalling/restarting'
}

# 0) host-side expected hash
$apkSize = if (Test-Path $Apk) { (Get-Item $Apk).Length } else { 0 }
"expected_apk=$Apk`nsize=$apkSize`nsha256=$apkHash" | Set-Content -Path (Join-Path $OutDir 'expected-apk.txt') -Encoding UTF8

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

# 1b) installed base.apk sha256 (for install verification, matches clean APK hash)
$pkgPath = (& $adb -s $Serial shell pm path com.agentos.vmprobe 2>$null | Out-String).Trim()
if ($pkgPath -match '^package:(.+)') {
    $remote = $Matches[1].Trim()
    $baseLocal = Join-Path $OutDir 'base.apk'
    & $adb -s $Serial pull $remote $baseLocal | Out-Null
    if (Test-Path $baseLocal) {
        $baseHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $baseLocal).Hash.ToLower()
        "[OK] base.apk sha256=$baseHash expected=$apkHash match=$($baseHash -eq $apkHash)" | Tee-Object -FilePath (Join-Path $OutDir 'base-apk-sha256.txt')
    }
}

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

# 4) logcat evidence (SSDP + manual device + cast)
$logPath = Join-Path $OutDir 'logcat-01-startup.txt'
$lc = & $adb -s $Serial logcat -d -v time
$lc | Set-Content -Path $logPath -Encoding UTF8
Write-Host "[OK] logcat -> $logPath"
$sync = $lc | Select-String -Pattern 'CastService|CastProxy|DlnaSender|CastManualStore|addManualDevice|removeManualDevice|manualDevice|manual:|SiteView|CastReceiver|natural end|auto-next|next_fail|low-battery|LanCastBridge|LanPortal|MaccmsSiteGuard|site-guard|ssdp reply|ssdp scan done'
if ($sync) {
    Write-Host '--- cast/manual/ssdp log lines (tail) ---'
    $sync | Select-Object -Last 16 | ForEach-Object { Write-Host $_.Line }
} else {
    Write-Host '[INFO] no cast/manual/ssdp log lines yet (open SiteView cast dialog or LanPortal preview page first)'
}

# 5) copy PC mock logs when available
$mockLogs = @(
    'D:\work\virtual\artifacts\3.5.125-real\dmr.log',
    'D:\work\virtual\artifacts\cast111-test\dmr.log',
    'D:\work\virtual\artifacts\cast111-test\origin.log'
)
foreach ($p in $mockLogs) {
    if (Test-Path $p) {
        $dest = Join-Path $OutDir ('pc-' + (Split-Path $p -Parent | Split-Path -Leaf) + '-' + (Split-Path $p -Leaf))
        Copy-Item $p $dest -Force
        Write-Host "[OK] copied $p -> $dest"
    }
}

Write-Host ''
Write-Host 'NEXT: follow tools\night-regression-3.5.125.md sections 1-5:'
Write-Host '  1) install/version/hash on 2020ba9a / KBUSQGGE998HH6R4 / A3FEUN4104H03842(250601) / d803a8e7 (+958 if online)'
Write-Host '  2) 3.5.124: PC-Mock-DMR(49170) + real receiver 1.0.4: 5~8x refresh returns all devices; cast/pause/seek/stop; maccms regression'
Write-Host '  3) 3.5.125: PC mock_dmr_manual.py on 49155/49255 (SSDP disabled); SiteView dialog add invalid/non-DLNA/timeout, add, cast/pause/seek/stop, persist after restart, delete, dedupe, last-device; LanPortal preview same; SSDP regression'
Write-Host '  4) retained video auto-next / image slideshow / notification / low-battery / store ANR regression'
Write-Host '  5) backfill README/roadmap/release/night md honestly with PASS/FAIL evidence'
Write-Host "Evidence dir: $OutDir"
exit 0