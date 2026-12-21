# 在 V1921A 上装包：adb install 会触发 vivo「继续安装」确认框，这里自动等框、点掉
param([string]$apk = "app\build\outputs\apk\debug\app-debug.apk")
$adb = "D:\Android\Sdk\platform-tools\adb.exe"
Set-Location "D:\work\virtual"
$job = Start-Job -ScriptBlock {
    param($adb, $apk)
    & $adb install -r $apk 2>&1
} -ArgumentList $adb, (Resolve-Path $apk).Path

$confirmed = $false
for ($i = 0; $i -lt 40; $i++) {
    Start-Sleep -Milliseconds 700
    if ($job.State -ne "Running") { break }
    & $adb shell uiautomator dump /sdcard/_i.xml > $null 2>&1
    $xml = & $adb shell cat /sdcard/_i.xml 2>$null
    if ($xml -match "继续安装" -and -not $confirmed) {
        & $adb shell input tap 540 2207
        $confirmed = $true
        Start-Sleep -Seconds 2
    }
}
$out = Receive-Job $job -Wait
Remove-Job $job -Force
$out