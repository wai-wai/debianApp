# 把 dist 里的 APK 发成 Gitee Release 附件，并生成 app-update.json
#
# 用法（token 走参数或环境变量 GITEE_TOKEN，二选一）：
#   $env:GITEE_TOKEN = 'xxxx'
#   pwsh -NoProfile -File tools\gitee_release.ps1 -Tag v3.4.2 -Name 3.4.2 -Apk dist\agentos-debian-3.4.2.apk -NotesFile tools\release-3.4.2.md
#
# 只建标签发版、不传附件时加 -NoUpload。
# 令牌在 Gitee → 设置 → 私人令牌 生成，勾选 projects 即可（Release 与附件上传都在这个权限下）。

param(
    [string]$Token = $env:GITEE_TOKEN,
    [Parameter(Mandatory)] [string]$Tag,
    [Parameter(Mandatory)] [string]$Name,
    [Parameter(Mandatory)] [string]$Apk,
    [string]$NotesFile,
    [string]$Owner = 'smalleryuan',
    [string]$Repo = 'debian-app',
    [string]$Target = 'master',
    [int]$VersionCode = 0,
    [switch]$NoUpload
)

$ErrorActionPreference = 'Stop'
$api = "https://gitee.com/api/v5/repos/$Owner/$Repo"

if (-not $Token) { throw '缺 access_token：设环境变量 GITEE_TOKEN 或传 -Token' }
if (-not (Test-Path $Apk)) { throw "找不到 APK：$Apk" }

$body = ''
if ($NotesFile -and (Test-Path $NotesFile)) { $body = Get-Content $NotesFile -Raw }
else { $body = "$Name（自动发布）" }

Write-Host "== 建 Release $Tag"
$release = Invoke-RestMethod -Method Post -Uri "$api/releases" -Body @{
    access_token     = $Token
    tag_name         = $Tag
    name             = $Name
    body             = $body
    target_commitish = $Target
    prerelease       = 'false'
} -TimeoutSec 60
Write-Host "   id=$($release.id)  tag=$($release.tag_name)"

if ($NoUpload) { return }

Write-Host "== 上传附件 $([IO.Path]::GetFileName($Apk))"
# Gitee 的 attach_files 只认标准 multipart，Invoke-RestMethod -Form 会被回 "Not Found Project"，改用 curl.exe
$file = (Resolve-Path $Apk).Path
$tmp = Join-Path $env:TEMP 'gitee_attach.json'
$code = & curl.exe -s -X POST "$api/releases/$($release.id)/attach_files?access_token=$Token" -F "file=@$file" -o $tmp -w '%{http_code}' --max-time 600
if ($code -ne '201') { throw "上传失败 http=$code  $((Get-Content $tmp -Raw))" }
$attach = Get-Content $tmp -Raw | ConvertFrom-Json
Write-Host "   download=$($attach.browser_download_url)"

# 给 App 内更新检查用的清单（字段与 agent-os 那套保持一致）
$manifest = [ordered]@{
    versionName = $Name
    versionCode = $VersionCode
    apkUrl      = $attach.browser_download_url
    notes       = ($body -split "`n" | Select-Object -First 12) -join "`n"
    publishedAt = (Get-Date).ToString('yyyy-MM-dd HH:mm:ss')
} | ConvertTo-Json -Depth 4
$out = Join-Path (Split-Path $Apk) 'app-update.json'
$manifest | Set-Content -Path $out -Encoding utf8
Write-Host "== 清单写到 $out"
