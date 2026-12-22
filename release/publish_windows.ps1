param(
    [Parameter(Mandatory = $false)]
    [string]$Tag = "",
    [Parameter(Mandatory = $false)]
    [string]$GithubRepo = "mattassusannahpi778-design/yancuoce-android",
    [switch]$UploadToRelease
)

$ErrorActionPreference = 'Stop'
$RootDir = Split-Path -Parent $PSScriptRoot
$WinDir = Join-Path $RootDir "windows-app"
$OutDir = Join-Path $WinDir "release-win"
$GhExe = "D:\gh_cli\bin\gh.exe"

$pkg = Get-Content (Join-Path $WinDir "package.json") -Raw -Encoding UTF8 | ConvertFrom-Json
$ver = $pkg.version
if ([string]::IsNullOrWhiteSpace($Tag)) { $Tag = "v$ver" }

Write-Host "=== 构建研错策 Windows 桌面端 v$ver ===" -ForegroundColor Cyan
Push-Location $WinDir
$env:ELECTRON_BUILDER_CACHE = "D:\electron_builder_cache"
$env:ELECTRON_BUILDER_BINARIES_MIRROR = "https://npmmirror.com/mirrors/electron-builder-binaries/"
$env:CSC_IDENTITY_AUTO_DISCOVERY = "false"

npm run build:web
if ($LASTEXITCODE -ne 0) { throw "前端构建失败" }
npx.cmd electron-builder --win nsis portable --x64
if ($LASTEXITCODE -ne 0) { throw "Windows 安装包打包失败" }
Pop-Location

$setupExe = Join-Path $OutDir "yancuoce-desktop-setup-$ver.exe"
$portableExe = Join-Path $OutDir "yancuoce-desktop-portable-$ver.exe"
$blockmap = "$setupExe.blockmap"
$latestYml = Join-Path $OutDir "latest.yml"

Write-Host "`nWindows 成品已生成：" -ForegroundColor Green
Get-Item $setupExe, $portableExe, $latestYml, $blockmap -ErrorAction SilentlyContinue | ForEach-Object {
    Write-Host ("  - {0} ({1:N2} MB)" -f $_.Name, ($_.Length / 1MB))
}

if ($UploadToRelease) {
    Write-Host "`n正在上传 Windows 安装包与自动更新清单至 GitHub Release $Tag ..." -ForegroundColor Cyan
    $files = @($setupExe, $portableExe, $latestYml, $blockmap) | Where-Object { Test-Path $_ }
    & $GhExe release upload $Tag @files --repo $GithubRepo --clobber
    if ($LASTEXITCODE -ne 0) { throw "上传 GitHub Release 失败" }
    Write-Host "上传完成！Windows 桌面端可通过香港镜像自动检测并升级。" -ForegroundColor Green
}
