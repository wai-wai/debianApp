# 在测试机上预置两条「自启」服务登记（绕过手点 UI），用于 0.65.0 的装机/重启自动拉起验收
# 这台机的 rootfs 是裸 Debian base：没有 python3，perl 也缺 IO::Socket::INET，
# 所以先用「写一行时间戳 + sleep」当探针——能看到这行就说明自启链路真的跑到了 guest 里
$ErrorActionPreference = "Stop"

function Cmd($port) {
    'echo "$(date +%H:%M:%S) port=' + $port + '" >> /tmp/autostart-' + $port + '.txt'
}

$rows = @(
    @("自启探针 8090", "8090"),
    @("自启探针 8096", "8096")
)

$list = New-Object System.Text.StringBuilder
foreach ($r in $rows) {
    [void]$list.Append($r[0] + "`t" + $r[1] + "`t/root`t" + (Cmd $r[1]) + "`t1`t`n")
}
$escaped = $list.ToString().Replace("&", "&amp;").Replace("<", "&lt;").Replace(">", "&gt;").Replace("`t", "&#9;")
$xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>`n<map>`n    <string name=`"list`">" + $escaped + "</string>`n</map>`n"

[IO.File]::WriteAllText("$env:TEMP\services.xml", $xml, (New-Object System.Text.UTF8Encoding($false)))
$xml
