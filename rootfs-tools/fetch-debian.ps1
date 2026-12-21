# 拉取 Debian bookworm arm64 rootfs，转成本 App 能解包的 tar.gz
# 用法：pwsh -File rootfs-tools\fetch-debian.ps1 [-Date 20261206_05:24]
param(
    [string]$Date = "",
    [string]$Suite = "bookworm",
    [string]$Arch = "arm64"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$cache = Join-Path $root "rootfs-tools\cache"
New-Item -ItemType Directory -Force -Path $cache | Out-Null

$indexUrl = "https://images.linuxcontainers.org/images/debian/$Suite/$Arch/default/"
if (-not $Date) {
    $html = (curl.exe -sS --max-time 60 $indexUrl) -join "`n"
    $hits = [regex]::Matches($html, 'href="(\d{8}_\d{2}%3A\d{2})/"')
    if ($hits.Count -eq 0) { throw "索引里找不到日期目录：$indexUrl" }
    $Date = $hits[$hits.Count - 1].Groups[1].Value
}
$dirUrl = $indexUrl + $Date + "/"
$xzUrl = $dirUrl + "rootfs.tar.xz"

$xz = Join-Path $cache "debian-$Suite-$Arch.tar.xz"
$gz = Join-Path $cache "debian-$Suite-$Arch.tar.gz"

if (-not (Test-Path $xz)) {
    Write-Host "下载 $xzUrl"
    curl.exe -L --fail --retry 3 -o $xz $xzUrl
} else {
    Write-Host "已有 $xz，跳过下载"
}

$size = (Get-Item $xz).Length
$sha = (Get-FileHash -Algorithm SHA256 $xz).Hash.ToLower()
Write-Host "xz 大小 $size 字节  sha256 $sha"
"$sha  debian-$Suite-$Arch.tar.xz ($Date)" | Set-Content (Join-Path $cache "SHA256SUMS.txt")

if (-not (Test-Path $gz) -or (Get-Item $gz).Length -lt 1000000) {
    Write-Host "流式转码 xz -> gz（不落盘解包，保留符号链接与权限位）"
    $sevenZip = "C:\Program Files\7-Zip\7z.exe"
    $gzip = "C:\Program Files\Git\usr\bin\gzip.exe"
    if (-not (Test-Path $sevenZip)) { throw "需要 7-Zip：$sevenZip" }
    if (-not (Test-Path $gzip)) { throw "需要 gzip：$gzip" }
    $cmd = '"' + $sevenZip + '" e -so -bd "' + $xz + '" | "' + $gzip + '" -6 > "' + $gz + '"'
    cmd.exe /c $cmd
    if ($LASTEXITCODE -ne 0) { throw "转码失败 exit=$LASTEXITCODE" }
}

$gsize = (Get-Item $gz).Length
Write-Host "gz 大小 $gsize 字节 -> $gz"