param(
    [switch]$SkipTests,
    [switch]$SkipMenuInstall,
    [string]$LocalRepository = (Join-Path (Split-Path -Parent $PSScriptRoot) ".m2repo")
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$mvn = Join-Path $root "mvnw.cmd"

Write-Host "==== MoBoxGame-Title 构建 ===="

if (-not (Test-Path -LiteralPath $mvn)) {
    Write-Host "找不到 Maven Wrapper：$mvn"
    exit 1
}

$repository = $LocalRepository -replace "\\", "/"
$originalMavenOpts = $env:MAVEN_OPTS
if ([string]::IsNullOrEmpty($originalMavenOpts)) {
    $env:MAVEN_OPTS = "-Dmaven.repo.local=$repository"
} else {
    $env:MAVEN_OPTS = "$originalMavenOpts -Dmaven.repo.local=$repository"
}

Push-Location $root
try {
    $menuRoot = Join-Path (Split-Path -Parent $root) "MoBoxGame-Menu"
    if (-not $SkipMenuInstall -and (Test-Path -LiteralPath $menuRoot)) {
        $menuMvn = Join-Path $menuRoot "mvnw.cmd"
        if (-not (Test-Path -LiteralPath $menuMvn)) {
            Write-Host "找不到 Menu Maven Wrapper：$menuMvn"
            exit 1
        }
        Write-Host "安装本地 MoBoxGame-Menu 0.1.0 到共享仓库"
        & $menuMvn -B -f (Join-Path $menuRoot "pom.xml") install -DskipTests
        if ($LASTEXITCODE -ne 0) {
            Write-Host "MoBoxGame-Menu 安装失败，退出码：$LASTEXITCODE"
            exit $LASTEXITCODE
        }
    }
    if ($SkipTests) {
        & $mvn -B clean package -DskipTests
    } else {
        & $mvn -B clean verify
    }
    if ($LASTEXITCODE -ne 0) {
        Write-Host "构建失败，退出码：$LASTEXITCODE"
        exit $LASTEXITCODE
    }
    Write-Host "构建完成：target\MoBoxGame-Title.jar"
} finally {
    $env:MAVEN_OPTS = $originalMavenOpts
    Pop-Location
}
