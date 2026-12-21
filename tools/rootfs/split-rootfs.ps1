# rootfs 分卷切分 + manifest 生成
# 用法: pwsh -File tools\rootfs\split-rootfs.ps1 [-Source <tgz>] [-OutDir <dir>] [-PartMB 80]
# 产物: <OutDir>\rootfs-debian.tgz.part0..N + manifest.json
param(
    [string]$Source = "D:\work\virtual\app\src\main\assets\rootfs-debian.tgz",
    [string]$OutDir = "D:\work\virtual\artifacts\rootfs-parts",
    [int]$PartMB = 80
)

$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
# 清旧产物，防止混入旧分卷
Get-ChildItem $OutDir -Filter 'rootfs-debian.tgz.part*' -ErrorAction SilentlyContinue | Remove-Item -Force

$src = Get-Item $Source
$srcSha = (Get-FileHash $src.FullName -Algorithm SHA256).Hash.ToLower()
$partSize = $PartMB * 1MB
$total = $src.Length
$n = [int][math]::Ceiling($total / $partSize)

$parts = @()
$buf = New-Object byte[] $partSize
$fs = [System.IO.File]::OpenRead($src.FullName)
try {
    for ($i = 0; $i -lt $n; $i++) {
        $read = 0
        while ($read -lt $partSize) {
            $n1 = $fs.Read($buf, $read, [int][math]::Min($partSize - $read, 4MB))
            if ($n1 -le 0) { break }
            $read += $n1
        }
        $name = "rootfs-debian.tgz.part$i"
        $path = Join-Path $OutDir $name
        $out = [System.IO.File]::Create($path)
        try { $out.Write($buf, 0, $read) } finally { $out.Dispose() }
        $pSha = (Get-FileHash $path -Algorithm SHA256).Hash.ToLower()
        $parts += [ordered]@{ name = $name; size = $read; sha256 = $pSha }
        Write-Output ("part$i  {0:N1} MB  sha256={1}" -f ($read / 1MB), $pSha.Substring(0, 12))
    }
} finally { $fs.Dispose() }

$manifest = [ordered]@{
    version   = "rootfs-$(Get-Date -Format 'yyyyMMdd')"
    source    = "rootfs-debian.tgz"
    size      = $total
    sha256    = $srcSha
    part_size = $partSize
    parts     = $parts
}
$json = $manifest | ConvertTo-Json -Depth 5
Set-Content -Path (Join-Path $OutDir 'manifest.json') -Value $json -Encoding UTF8
Write-Output "manifest: $(Join-Path $OutDir 'manifest.json')"
Write-Output "total=$total sha256=$srcSha parts=$n"
