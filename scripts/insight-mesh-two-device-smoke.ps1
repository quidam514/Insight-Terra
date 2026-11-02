param(
    [string]$SerialA = "",
    [string]$SerialB = "",
    [string]$AdbPath = "",
    [string]$GradleTask = ":app:assembleDebug",
    [string]$PackageName = "com.vasyl.survivalai",
    [string]$ActivityName = ".app.MainActivity",
    [switch]$SkipBuild,
    [switch]$SkipInstall
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot

function Resolve-AdbPath {
    param([string]$Candidate)
    if ($Candidate -and (Test-Path $Candidate)) {
        return (Resolve-Path $Candidate).Path
    }
    $localProperties = Join-Path $repoRoot "local.properties"
    if (Test-Path $localProperties) {
        $sdkLine = Get-Content $localProperties | Where-Object { $_ -like "sdk.dir=*" } | Select-Object -First 1
        if ($sdkLine) {
            $sdkDir = $sdkLine.Substring("sdk.dir=".Length).Replace("\\", "\").Replace("\:", ":")
            $adb = Join-Path $sdkDir "platform-tools\adb.exe"
            if (Test-Path $adb) {
                return (Resolve-Path $adb).Path
            }
        }
    }
    $fromPath = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($fromPath) {
        return $fromPath.Source
    }
    throw "adb.exe was not found. Pass -AdbPath or set sdk.dir in local.properties."
}

function Invoke-Adb {
    param([string]$Serial, [string[]]$Args)
    & $script:Adb -s $Serial @Args
    if ($LASTEXITCODE -ne 0) {
        throw "adb failed for ${Serial}: $($Args -join ' ')"
    }
}

function Grant-OptionalPermission {
    param([string]$Serial, [string]$Permission)
    & $script:Adb -s $Serial shell pm grant $PackageName $Permission | Out-Null
}

$script:Adb = Resolve-AdbPath -Candidate $AdbPath
Write-Host "Using adb: $script:Adb"
& $script:Adb devices -l

$devices = (& $script:Adb devices | Select-String -Pattern "^emulator-\d+\s+device$").ForEach({ ($_ -split "\s+")[0] })
if (-not $SerialA -or -not $SerialB) {
    if ($devices.Count -lt 2) {
        throw "Need at least two running emulator devices. Start two AVDs and rerun."
    }
    if (-not $SerialA) { $SerialA = $devices[0] }
    if (-not $SerialB) { $SerialB = $devices[1] }
}
if ($SerialA -eq $SerialB) {
    throw "SerialA and SerialB must be different devices."
}
Write-Host "Device A: $SerialA"
Write-Host "Device B: $SerialB"

$brokerScript = Join-Path $PSScriptRoot "insight-mesh-debug-broker.py"
$brokerOutLog = Join-Path $repoRoot "build\insight-mesh-debug-broker.out.log"
$brokerErrLog = Join-Path $repoRoot "build\insight-mesh-debug-broker.err.log"
New-Item -ItemType Directory -Path (Split-Path -Parent $brokerOutLog) -Force | Out-Null
$brokerArgs = @($brokerScript, "--host", "127.0.0.1", "--port", "8765")
$broker = Start-Process -FilePath "python" -ArgumentList $brokerArgs -WorkingDirectory $repoRoot -RedirectStandardOutput $brokerOutLog -RedirectStandardError $brokerErrLog -WindowStyle Hidden -PassThru
Start-Sleep -Seconds 1
try {
    Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:8765/reset" -Body "{}" -ContentType "application/json" | Out-Null
    if (-not $SkipBuild) {
        & (Join-Path $repoRoot "gradlew.bat") $GradleTask --console=plain
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed."
        }
    }
    $apk = Join-Path $repoRoot "app\build\outputs\apk\debug\app-debug.apk"
    if (-not (Test-Path $apk)) {
        throw "APK not found: $apk"
    }
    if (-not $SkipInstall) {
        Invoke-Adb -Serial $SerialA -Args @("install", "-r", $apk)
        Invoke-Adb -Serial $SerialB -Args @("install", "-r", $apk)
    }
    foreach ($serial in @($SerialA, $SerialB)) {
        Invoke-Adb -Serial $serial -Args @("shell", "am", "force-stop", $PackageName)
        foreach ($permission in @(
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.CAMERA",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN"
        )) {
            Grant-OptionalPermission -Serial $serial -Permission $permission
        }
        Invoke-Adb -Serial $serial -Args @("shell", "am", "start", "-n", "$PackageName/$ActivityName")
    }
    Write-Host ""
    Write-Host "Broker is running at http://127.0.0.1:8765 and emulator apps reach it as http://10.0.2.2:8765."
    Write-Host "Complete any onboarding, open Insight Mesh on both devices, set names MeshA and MeshB, then add contacts and exchange messages."
    Write-Host "Broker stdout log: $brokerOutLog"
    Write-Host "Broker stderr log: $brokerErrLog"
}
finally {
    Write-Host "Broker PID: $($broker.Id). Stop it with: Stop-Process -Id $($broker.Id)"
}
