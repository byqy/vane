<#
    审计日志保留期清理（ADR-023 §8）。用维护账号执行；应用账号无 DELETE 权限。

    用法：
      powershell -ExecutionPolicy Bypass -File .\db\maintenance\audit-retention.ps1
      powershell -ExecutionPolicy Bypass -File .\db\maintenance\audit-retention.ps1 -RetentionDays 365
#>
param(
    [ValidateRange(1, 36500)]
    [int]$RetentionDays = $(if ($env:AUDIT_RETENTION_DAYS) { [int]$env:AUDIT_RETENTION_DAYS } else { 730 }),
    [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { 'vane' }),
    [string]$Host_ = $(if ($env:DB_HOST) { $env:DB_HOST } else { 'localhost' }),
    [int]$Port = $(
        if ($env:DB_PORT) {
            # 兼容 .env 中的 host:port 写法（如 127.0.0.1:55432）
            $parts = $env:DB_PORT.Split(':')
            [int]$parts[$parts.Length - 1]
        } else { 5432 }
    ),
    [string]$User = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'postgres' }),
    [string]$Container = $(if ($env:DB_CONTAINER) { $env:DB_CONTAINER } else { 'vane-postgres-1' })
)

$ErrorActionPreference = 'Stop'
$script = Join-Path $PSScriptRoot 'audit-retention.sql'

$psql = Get-Command psql -ErrorAction SilentlyContinue
if ($psql) {
    $env:PGPASSWORD = $env:DB_PASSWORD
    & psql -h $Host_ -p $Port -U $User -d $Database -v ON_ERROR_STOP=1 -v retention_days=$RetentionDays -f $script
    if ($LASTEXITCODE -ne 0) { throw "psql 清理失败，退出码 $LASTEXITCODE" }
    Write-Host "审计日志清理完成：保留 $RetentionDays 天"
    exit 0
}

$docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $docker) { throw '未找到 psql 或 docker，请安装其一后再执行' }

Get-Content $script -Raw | & docker exec -i $Container psql -U $User -d $Database -v ON_ERROR_STOP=1 -v retention_days=$RetentionDays -f -
if ($LASTEXITCODE -ne 0) { throw "docker exec psql 清理失败，退出码 $LASTEXITCODE" }
Write-Host "审计日志清理完成：保留 $RetentionDays 天"
