# 生成 Nginx 使用的自签名证书（仅本机/内网验证用，浏览器会提示不受信任）
# 输出：deploy/nginx/certs/server.crt 与 server.key
# 用法：powershell -ExecutionPolicy Bypass -File .\generate-self-signed-cert.ps1

param(
    [string]$OutDir = (Join-Path $PSScriptRoot "certs"),
    [string]$CommonName = "localhost",
    [int]$Days = 825
)

$ErrorActionPreference = "Stop"

# 优先使用 PATH 中的 openssl，其次使用 Git 自带的 openssl
$openssl = $null
$cmd = Get-Command openssl -ErrorAction SilentlyContinue
if ($cmd) {
    $openssl = $cmd.Source
} elseif (Test-Path "D:\Tool\Git\usr\bin\openssl.exe") {
    $openssl = "D:\Tool\Git\usr\bin\openssl.exe"
} else {
    throw "未找到 openssl，请安装 Git for Windows 或把 openssl 加入 PATH"
}

# Git 自带 openssl 的默认配置路径可能指向不存在的系统目录，显式指定
$gitConf = "D:\Tool\Git\usr\ssl\openssl.cnf"
if ((-not $env:OPENSSL_CONF -or -not (Test-Path $env:OPENSSL_CONF)) -and (Test-Path $gitConf)) {
    $env:OPENSSL_CONF = $gitConf
}

New-Item -ItemType Directory -Path $OutDir -Force | Out-Null
$crt = Join-Path $OutDir "server.crt"
$key = Join-Path $OutDir "server.key"

# SAN 同时包含 localhost 与 127.0.0.1，直接访问 https://127.0.0.1 也可用
$opensslArgs = @(
    "req", "-x509", "-nodes", "-newkey", "rsa:2048", "-days", "$Days",
    "-keyout", $key, "-out", $crt,
    "-subj", "/C=CN/ST=Local/L=Local/O=PersonalStudyWorkbench/CN=$CommonName",
    "-addext", "subjectAltName=DNS:$CommonName,IP:127.0.0.1"
)
& $openssl @opensslArgs

if ($LASTEXITCODE -ne 0) {
    throw "openssl 生成证书失败，退出码 $LASTEXITCODE"
}

Write-Host "证书已生成：" -ForegroundColor Green
Write-Host "  证书：$crt"
Write-Host "  私钥：$key"
Write-Host "有效期：$Days 天；CN=$CommonName；SAN=DNS:$CommonName,IP:127.0.0.1"
