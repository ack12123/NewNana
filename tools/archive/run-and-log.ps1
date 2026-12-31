param(
    [string]$Package = "com.tutupai.newnana",
    [string]$Activity = ".MainActivity",
    [int]$WaitSeconds = 6,
    [switch]$SkipForceStop
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$logDir = Join-Path $projectRoot "build\logs\$timestamp"
New-Item -ItemType Directory -Path $logDir -Force | Out-Null

function Invoke-Adb {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & adb @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "adb $($Arguments -join ' ') failed with exit code $LASTEXITCODE"
    }
}

function Save-AdbLog {
    param(
        [string]$Name,
        [string[]]$Arguments
    )
    $path = Join-Path $logDir $Name
    & adb @Arguments 2>&1 | Out-File -FilePath $path -Encoding utf8
    Write-Host "Saved $path"
}

$device = (& adb devices) | Select-String -Pattern "\sdevice$" | Select-Object -First 1
if (-not $device) {
    throw "No adb device is connected."
}

Invoke-Adb logcat -b crash -c
Invoke-Adb logcat -c
if (-not $SkipForceStop) {
    & adb shell am force-stop $Package | Out-Null
}

$startOutput = & adb shell am start -W -n "$Package/$Activity" 2>&1
$startOutput | Out-File -FilePath (Join-Path $logDir "start.txt") -Encoding utf8
$startOutput | Write-Host

Start-Sleep -Seconds $WaitSeconds
$pidOutput = (& adb shell pidof $Package 2>&1 | Out-String).Trim()
$pidOutput | Out-File -FilePath (Join-Path $logDir "pid.txt") -Encoding utf8

Save-AdbLog "crash.txt" @("logcat", "-d", "-b", "crash", "-v", "threadtime")
Save-AdbLog "main.txt" @("logcat", "-d", "-v", "threadtime")
Save-AdbLog "errors.txt" @(
    "logcat", "-d", "-v", "threadtime",
    "AndroidRuntime:E", "libc:F", "DEBUG:F", "RenderThread:E",
    "ActivityManager:E", "WindowManager:E", "*:S"
)

$fatalPattern = "FATAL EXCEPTION|AndroidRuntime|Process: $([regex]::Escape($Package))|SIGSEGV|SIGABRT|Fatal signal|ANR in"
$matches = Get-Content -Path (Join-Path $logDir "main.txt") |
    Select-String -Pattern $fatalPattern
$matches | Out-File -FilePath (Join-Path $logDir "fatal-filtered.txt") -Encoding utf8

if (-not $pidOutput) {
    throw "App process is not running after launch. See $logDir"
}

Write-Host "App PID: $pidOutput"
if ($matches) {
    Write-Host "Fatal-looking log lines were found. See $(Join-Path $logDir 'fatal-filtered.txt')"
    exit 2
}

Write-Host "Run completed without fatal log lines. Logs: $logDir"
