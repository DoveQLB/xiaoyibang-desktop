param(
    [switch]$OpenNavicat,
    [switch]$Quiet
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$mysqlRoot = Join-Path $root "XiaoYiBang_Portable\mysql"
$mysqld = Join-Path $mysqlRoot "bin\mysqld.exe"
$mysql = Join-Path $mysqlRoot "bin\mysql.exe"
$mysqladmin = Join-Path $mysqlRoot "bin\mysqladmin.exe"
$stateRoot = Join-Path $root "database\local-mysql8"
$dataDir = Join-Path $stateRoot "data"
$logDir = Join-Path $stateRoot "logs"
$ini = Join-Path $stateRoot "my.ini"
$logFile = Join-Path $logDir "recovery.log"
$errorLog = Join-Path $logDir "mysql-error.log"
$pidFile = Join-Path $logDir "mysqld.pid"
$initLog = Join-Path $logDir "mysql-init.log"
$bootstrap = Join-Path $root "database\local_mysql8_bootstrap.sql"
$schema = Join-Path $root "src\main\resources\sql\schema.sql"
$initializedMarker = Join-Path $dataDir ".initialized"
$provisionedMarker = Join-Path $dataDir ".provisioned"
$rootPassword = "XybRoot_Local_2026!"
$port = 3306

function Log([string]$message) {
    try {
        $line = "[{0}] {1}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"), $message
        Add-Content -LiteralPath $logFile -Value $line -Encoding UTF8
        if (-not $Quiet) { Write-Host $message }
    } catch {}
}

function Fail([string]$message) {
    Log "ERROR: $message"
    if (-not $Quiet) { Write-Host $message -ForegroundColor Red }
    exit 1
}

function Test-Port3306 {
    $client = $null
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $iar = $client.BeginConnect("127.0.0.1", $port, $null, $null)
        if (-not $iar.AsyncWaitHandle.WaitOne(350)) { return $false }
        $client.EndConnect($iar)
        return $true
    } catch {
        return $false
    } finally {
        if ($client -ne $null) { $client.Close() }
    }
}

function Test-Schema([string]$password) {
    if ($password) { $env:MYSQL_PWD = $password }
    else { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
    $args = @(
        "--protocol=TCP", "--host=127.0.0.1", "--port=$port", "--user=campus",
        "--default-character-set=utf8mb4", "--batch", "--skip-column-names",
        "xiaoyibang", "--execute=SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='xiaoyibang'"
    )
    $old = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $count = (& $mysql @args 2>$null | Out-String).Trim()
        return ($LASTEXITCODE -eq 0 -and $count -match '^\d+$')
    } finally {
        $ErrorActionPreference = $old
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

function Install-StartupShortcut {
    try {
        $vbs = Join-Path $root "tools\start-local-mysql8-hidden.vbs"
        if (-not (Test-Path -LiteralPath $vbs)) { return }
        $startup = [Environment]::GetFolderPath("Startup")
        $link = Join-Path $startup "XiaoYiBang-MySQL8.lnk"
        $shell = New-Object -ComObject WScript.Shell
        $shortcut = $shell.CreateShortcut($link)
        $shortcut.TargetPath = Join-Path $env:SystemRoot "System32\wscript.exe"
        $shortcut.Arguments = "`"$vbs`""
        $shortcut.WorkingDirectory = $root
        $shortcut.WindowStyle = 7
        $shortcut.Description = "Start XiaoYiBang local MySQL 8 on 127.0.0.1:3306"
        $shortcut.Save()
    } catch {
        Log "Warning: could not install startup shortcut: $($_.Exception.Message)"
    }
}

try {
    New-Item -ItemType Directory -Path $stateRoot, $dataDir, $logDir -Force | Out-Null
    foreach ($required in @($mysqld, $mysql, $mysqladmin, $bootstrap, $schema)) {
        if (-not (Test-Path -LiteralPath $required)) { Fail "Required file missing: $required" }
    }

    if (Test-Port3306) {
        if (Test-Schema "CampusLoop_Dev_2026!") {
            $env:MYSQL_PWD = "CampusLoop_Dev_2026!"
            $sourcePath = $schema.Replace("\", "/")
            & $mysql --protocol=TCP --host=127.0.0.1 --port=$port --user=campus --default-character-set=utf8mb4 xiaoyibang --execute="SOURCE $sourcePath" 2>$null | Out-Null
            $repairCode = $LASTEXITCODE
            Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
            if ($repairCode -ne 0) { Fail "The existing MySQL server is reachable, but the schema could not be verified." }
            # Older Navicat clients cannot negotiate caching_sha2_password. Keep
            # the local-only development accounts compatible with both Navicat and Connector/J.
            $env:MYSQL_PWD = $rootPassword
            $nativeSql = "ALTER USER 'campus'@'%' IDENTIFIED WITH mysql_native_password BY 'CampusLoop_Dev_2026!'; ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY 'XybRoot_Local_2026!'; ALTER USER 'xiaoyibang'@'%' IDENTIFIED WITH mysql_native_password BY 'XybApp_Local_2026!'; FLUSH PRIVILEGES;"
            & $mysql --protocol=TCP --host=127.0.0.1 --port=$port --user=root --default-character-set=utf8mb4 "--execute=$nativeSql" 2>$null | Out-Null
            $nativeCode = $LASTEXITCODE
            Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
            if ($nativeCode -ne 0) { Fail "The existing MySQL accounts could not be switched to Navicat-compatible authentication." }
            Log "MySQL 8 is already running on 127.0.0.1:3306, and the campus account can query xiaoyibang."
            Install-StartupShortcut
            if ($OpenNavicat) {
                $navicat = "C:\Program Files\PremiumSoft\Navicat Premium\navicat.exe"
                if (Test-Path -LiteralPath $navicat) { Start-Process -FilePath $navicat }
            }
            exit 0
        }
        Fail "Port 3306 is occupied, but the campus account cannot query the expected xiaoyibang database."
    }

    $base = $mysqlRoot.Replace("\", "/")
    $data = $dataDir.Replace("\", "/")
    $err = $errorLog.Replace("\", "/")
    $pidPath = $pidFile.Replace("\", "/")
    $iniText = @"
[mysqld]
basedir="$base"
datadir="$data"
port=$port
bind-address=127.0.0.1
character-set-server=utf8mb4
collation-server=utf8mb4_0900_ai_ci
default_authentication_plugin=caching_sha2_password
lower_case_table_names=1
max_connections=100
innodb_buffer_pool_size=128M
performance_schema=OFF
mysqlx=0
secure-file-priv=NULL
log-error="$err"
pid-file="$pidPath"

[client]
port=$port
default-character-set=utf8mb4
"@
    [System.IO.File]::WriteAllText($ini, $iniText, (New-Object System.Text.UTF8Encoding($false)))

    if (-not (Test-Path -LiteralPath $initializedMarker)) {
        $residual = @(Get-ChildItem -LiteralPath $dataDir -Force -ErrorAction SilentlyContinue)
        if ($residual.Count -gt 0) {
            Log "Cleaning an incomplete local MySQL data directory."
            $fullData = [System.IO.Path]::GetFullPath($dataDir)
            $fullState = [System.IO.Path]::GetFullPath($stateRoot)
            if (-not $fullData.StartsWith($fullState + "\", [System.StringComparison]::OrdinalIgnoreCase)) { throw "Unsafe data path" }
            [System.IO.Directory]::Delete($fullData, $true)
            New-Item -ItemType Directory -Path $dataDir -Force | Out-Null
        }
        Log "First run: initializing the persistent MySQL 8 development database."
        $old = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            $lines = & $mysqld "--defaults-file=$ini" "--initialize-insecure" "--console" 2>&1
            $initCode = $LASTEXITCODE
        } finally { $ErrorActionPreference = $old }
        $text = (@($lines) | ForEach-Object { $_.ToString() }) -join [Environment]::NewLine
        if ($text) { [System.IO.File]::WriteAllText($initLog, $text + [Environment]::NewLine, (New-Object System.Text.UTF8Encoding($false))) }
        if ($initCode -ne 0) { Fail "MySQL initialization failed with exit code $initCode. See $initLog" }
        [System.IO.File]::WriteAllText($initializedMarker, "initialized", (New-Object System.Text.UTF8Encoding($false)))
    }

    $serverArgs = "--defaults-file=`"$ini`""
    Start-Process -FilePath $mysqld -ArgumentList $serverArgs -WindowStyle Hidden | Out-Null
    $ready = $false
    for ($i = 0; $i -lt 120; $i++) {
        if (Test-Port3306) { $ready = $true; break }
        Start-Sleep -Milliseconds 250
    }
    if (-not $ready) { Fail "MySQL 8 did not become ready on 127.0.0.1:3306. See $errorLog" }

    if (-not (Test-Path -LiteralPath $provisionedMarker)) {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $mysql
        $psi.Arguments = "--protocol=TCP --host=127.0.0.1 --port=$port --user=root --default-character-set=utf8mb4"
        $psi.UseShellExecute = $false
        $psi.CreateNoWindow = $true
        $psi.RedirectStandardInput = $true
        $psi.RedirectStandardError = $true
        $boot = [System.Diagnostics.Process]::Start($psi)
        $sqlText = [System.IO.File]::ReadAllText($bootstrap, [System.Text.Encoding]::UTF8)
        $boot.StandardInput.Write($sqlText)
        $boot.StandardInput.Close()
        $boot.WaitForExit()
        if ($boot.ExitCode -ne 0) { Fail ("Account bootstrap failed: " + $boot.StandardError.ReadToEnd()) }
        [System.IO.File]::WriteAllText($provisionedMarker, "provisioned", (New-Object System.Text.UTF8Encoding($false)))
        Log "Database and development accounts created."
    }

    $env:MYSQL_PWD = $rootPassword
    $sourcePath = $schema.Replace("\", "/")
    & $mysql --protocol=TCP --host=127.0.0.1 --port=$port --user=root --default-character-set=utf8mb4 xiaoyibang --execute="SOURCE $sourcePath" 2>$null | Out-Null
    $schemaCode = $LASTEXITCODE
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    if ($schemaCode -ne 0) { Fail "The schema could not be applied. See $errorLog" }

    $env:MYSQL_PWD = "CampusLoop_Dev_2026!"
    & $mysqladmin --protocol=TCP --host=127.0.0.1 --port=$port --user=campus ping 2>$null | Out-Null
    $pingCode = $LASTEXITCODE
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    if ($pingCode -ne 0) { Fail "MySQL started, but the campus account failed its connection test." }

    Install-StartupShortcut
    Log "READY: MySQL 8 is running on 127.0.0.1:3306."
    Log "Navicat: open the existing MySQL 8 connection; user campus, password CampusLoop_Dev_2026!, database xiaoyibang."
    if ($OpenNavicat) {
        $navicat = "C:\Program Files\PremiumSoft\Navicat Premium\navicat.exe"
        if (Test-Path -LiteralPath $navicat) { Start-Process -FilePath $navicat }
    }
    exit 0
} catch {
    Fail $_.Exception.Message
}
