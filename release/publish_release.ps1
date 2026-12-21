param(
    [Parameter(Mandatory = $false)]
    [string]$VersionName = "",
    [Parameter(Mandatory = $false)]
    [int]$VersionCode = 0,
    [Parameter(Mandatory = $false)]
    [string]$GithubRepo = "mattassusannahpi778-design/yancuoce-android",
    [Parameter(Mandatory = $false)]
    [string]$Changelog = "修复已知问题并优化错题归类体验",
    [switch]$Mandatory,
    [switch]$AutoConfirm,
    [switch]$PushGitTag,
    [switch]$SkipGradleBuild
)

$ErrorActionPreference = 'Stop'
$RootDir = Split-Path -Parent $PSScriptRoot
$AndroidDir = Join-Path $RootDir "android-app"
$VersionPropsPath = Join-Path $AndroidDir "version.properties"
$DistDir = Join-Path $PSScriptRoot "dist"
$GradleBat = "C:\Users\lyx\.gradle\wrapper\dists\gradle-9.4.1-bin\45w7kj7s8jzqenl33wrwa0aoj\gradle-9.4.1\bin\gradle.bat"

# Read existing version.properties
$props = @{}
if (Test-Path $VersionPropsPath) {
    Get-Content $VersionPropsPath | ForEach-Object {
        if ($_ -match '^([^=]+)=(.*)$') { $props[$matches[1].Trim()] = $matches[2].Trim() }
    }
}
$curCode = if ($props.ContainsKey("VERSION_CODE")) { [int]$props["VERSION_CODE"] } else { 1 }
$curName = if ($props.ContainsKey("VERSION_NAME")) { $props["VERSION_NAME"] } else { "1.0.0" }

if ($VersionCode -le 0) { $VersionCode = $curCode }
if ([string]::IsNullOrWhiteSpace($VersionName)) { $VersionName = $curName }

Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  研错策 (YanCuoCe) — 确认式 APK 自动发版流水线" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  目标版本: v$VersionName (versionCode = $VersionCode)"
Write-Host "  托管仓库: https://github.com/$GithubRepo"
$ChangelogItems = @($Changelog -split '\|' | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne '' })
Write-Host "  更新日志:"
foreach ($line in $ChangelogItems) { Write-Host "    - $line" }
Write-Host ""

if (-not $AutoConfirm) {
    $ans = Read-Host "确认构建签名 APK 并生成用户手机 OTA 自动更新清单吗？[Y/N]"
    if ($ans -notin @('Y', 'y', 'yes', 'YES')) {
        Write-Host "已取消发版。" -ForegroundColor Yellow
        exit 0
    }
}

# 1. Write updated version.properties (STRICT UTF-8 WITHOUT BOM so Java Properties reads VERSION_CODE cleanly!)
$manifestUrl = "https://github.com/$GithubRepo/releases/latest/download/version.json"
$propsContent = "VERSION_CODE=$VersionCode`nVERSION_NAME=$VersionName`nOTA_MANIFEST_URL=$manifestUrl`n"
[System.IO.File]::WriteAllText($VersionPropsPath, $propsContent, (New-Object System.Text.UTF8Encoding($false)))

# 2. Build Signed Release APK
if (-not $SkipGradleBuild) {
    Write-Host "`n[1/4] 正在编译并签名 Release APK..." -ForegroundColor Green
    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
    Push-Location $AndroidDir
    & $GradleBat assembleRelease --no-daemon
    if ($LASTEXITCODE -ne 0) {
        Pop-Location
        throw "Gradle assembleRelease 失败！"
    }
    Pop-Location
} else {
    Write-Host "`n[1/4] 复用刚构建完成的最新签名 Release APK..." -ForegroundColor Green
}

$BuiltApk = Join-Path $AndroidDir "app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $BuiltApk)) {
    $AltApk = "E:\yancuoce_build\app\outputs\apk\release\app-release.apk"
    if (Test-Path $AltApk) { $BuiltApk = $AltApk }
}
if (-not (Test-Path $BuiltApk)) {
    throw "未找到构建产物: $BuiltApk"
}

# 3. Copy to release/dist, verify actual APK versionCode via aapt2, and compute SHA-256
New-Item -ItemType Directory -Path $DistDir -Force | Out-Null
$DistApk = Join-Path $DistDir "yancuoce-release.apk"
Copy-Item $BuiltApk $DistApk -Force

$aapt2 = "C:\Users\lyx\AppData\Local\Android\Sdk\build-tools\36.0.0\aapt2.exe"
if (Test-Path $aapt2) {
    $badging = (& $aapt2 dump badging $DistApk | Select-String 'package:' | Select-Object -First 1).ToString()
    if ($badging -notmatch "versionCode='$VersionCode'") {
        throw "APK versionCode 校验失败！期望 $VersionCode，实际: $badging"
    }
    Write-Host "[2/4] aapt2 校验通过: $badging" -ForegroundColor Green
}

$sha256 = (Get-FileHash -Path $DistApk -Algorithm SHA256).Hash.ToLower()
$fileSize = (Get-Item $DistApk).Length

Write-Host "[2/4] 签名包 SHA-256: $sha256 ($([math]::Round($fileSize/1MB, 2)) MB)" -ForegroundColor Green

# 4. Generate version.json with GitHub Releases + Domestic Mirror Fallbacks
$apkPrimaryUrl = "https://github.com/$GithubRepo/releases/latest/download/yancuoce-release.apk"
$manifestObj = [ordered]@{
    versionCode   = $VersionCode
    versionName   = $VersionName
    releaseDate   = (Get-Date).ToString("yyyy-MM-dd")
    mandatory     = [bool]$Mandatory
    changelog     = $ChangelogItems
    sha256        = $sha256
    fileSizeBytes = $fileSize
    downloadUrls  = @(
        $apkPrimaryUrl,
        "https://ghfast.top/$apkPrimaryUrl",
        "https://gh-proxy.com/$apkPrimaryUrl"
    )
}
$manifestJson = $manifestObj | ConvertTo-Json -Depth 5
$ManifestPath = Join-Path $DistDir "version.json"
[System.IO.File]::WriteAllText($ManifestPath, $manifestJson, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "[3/4] 已生成 OTA 更新清单: $ManifestPath" -ForegroundColor Green

# 5. Optional Git tag push to trigger GitHub Actions auto-publish
if ($PushGitTag) {
    Write-Host "[4/4] 正在打标 v$VersionName 并推送至 GitHub 触发自动发布..." -ForegroundColor Green
    Push-Location $RootDir
    git add android-app/version.properties
    git commit -m "chore(release): bump to v$VersionName ($VersionCode)"
    git tag -a "v$VersionName" -m "Release v$VersionName"
    git push origin HEAD --tags
    Pop-Location
} else {
    Write-Host "[4/4] 本地签名发版产物已就绪（如需自动推到 GitHub Releases，加参数 -PushGitTag 或配置 GitHub Actions）。" -ForegroundColor Cyan
}

Write-Host "`n发布产物："
Write-Host "  APK  : $DistApk"
Write-Host "  清单 : $ManifestPath"
