$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $scriptDir
$realRoot = $root
$virtualDrive = $null
$substExe = Join-Path $env:SystemRoot "System32\subst.exe"

# MySQL on Windows cannot open data files below a Unicode path. Map the package
# to a temporary ASCII drive letter whenever its real path is not plain ASCII.
if ($root -notmatch '^[A-Za-z]:\\[A-Za-z0-9_.\\-]*$') {
    foreach ($code in 90..68) {
        $candidate = ([char]$code).ToString() + ":"
        if (Test-Path -LiteralPath ($candidate + "\")) { continue }
        & $substExe $candidate $realRoot 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0 -and (Test-Path -LiteralPath ($candidate + "\launcher\XiaoYiBang.ps1"))) {
            $virtualDrive = $candidate
            $root = $candidate + "\"
            $scriptDir = $root + "launcher"
            break
        }
    }
    if ($null -eq $virtualDrive) {
        throw "XiaoYiBang could not create a temporary ASCII drive for its portable files."
    }
}

$appDir = Join-Path $root "app"
$mysqlRoot = Join-Path $root "mysql"
$mysqld = Join-Path $mysqlRoot "bin\mysqld.exe"
$mysql = Join-Path $mysqlRoot "bin\mysql.exe"
$mysqladmin = Join-Path $mysqlRoot "bin\mysqladmin.exe"
$runtime = Join-Path $root "runtime"
$java = Join-Path $runtime "bin\javaw.exe"
$jar = Join-Path $appDir "xiaoyibang.jar"
$dataRoot = Join-Path $root "data"
$dataDir = Join-Path $dataRoot "mysql"
$logDir = Join-Path $root "logs"
$ini = Join-Path $scriptDir "my.ini"
$props = Join-Path $runtime "xiaoyibang.properties"
$bootstrap = Join-Path $scriptDir "bootstrap.sql"
$provisioned = Join-Path $dataDir ".provisioned"
$initialized = Join-Path $dataDir ".initialized"
$initOutputLog = Join-Path $logDir "mysql-init.log"
$rootPassword = "XybRoot_Local_2026!"
$appPassword = "XybApp_Local_2026!"
$logFile = Join-Path $logDir "launcher.log"
$serverProcess = $null
$exitCode = 0

function Log([string]$message) {
    $line = "[{0}] {1}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"), $message
    try { Add-Content -LiteralPath $logFile -Value $line -Encoding UTF8 } catch {}
}

function Show-Error([string]$message) {
    try {
        $shell = New-Object -ComObject WScript.Shell
        $shell.Popup($message, 0, "XiaoYiBang", 16) | Out-Null
    } catch {}
}

function Test-FreePort([int]$port) {
    $listener = $null
    try {
        $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $port)
        $listener.Start()
        return $true
    } catch {
        return $false
    } finally {
        if ($listener -ne $null) { try { $listener.Stop() } catch {} }
    }
}

function Write-TextUtf8NoBom([string]$path, [string]$text) {
    $encoding = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $text, $encoding)
}

function Get-PrivateMysqlProcesses {
    try {
        return @(Get-CimInstance Win32_Process -Filter "Name='mysqld.exe'" -ErrorAction SilentlyContinue |
            Where-Object {
                $_.ExecutablePath -and ($_.ExecutablePath -ieq $mysqld) -and
                $_.CommandLine -and ($_.CommandLine.IndexOf($ini, [System.StringComparison]::OrdinalIgnoreCase) -ge 0)
            })
    } catch {
        return @()
    }
}

try {
    New-Item -ItemType Directory -Path $logDir, $dataDir -Force | Out-Null
    Log "Portable launcher starting. Root=$root Source=$realRoot VirtualDrive=$virtualDrive"
    foreach ($required in @($mysqld, $mysql, $mysqladmin, $java, $jar, $bootstrap)) {
        if (-not (Test-Path -LiteralPath $required)) { throw "Required file is missing: $required" }
    }

    # Clean up only an orphaned server belonging to this exact portable folder.
    try {
        Get-PrivateMysqlProcesses |
            ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
        Start-Sleep -Milliseconds 500
    } catch {}

    $port = 0
    for ($p = 33306; $p -le 33330; $p++) {
        if (Test-FreePort $p) { $port = $p; break }
    }
    if ($port -eq 0) { throw "No free local port was found between 33306 and 33330." }
    Log "Selected loopback port $port"

    $base = $mysqlRoot.Replace("\", "/")
    $datadir = $dataDir.Replace("\", "/")
    $errorLog = (Join-Path $logDir "mysql-error.log").Replace("\", "/")
    $pidFile = (Join-Path $dataDir "mysqld.pid").Replace("\", "/")
    $iniText = @"
[mysqld]
basedir="$base"
datadir="$datadir"
port=$port
bind-address=127.0.0.1
character-set-server=utf8mb4
collation-server=utf8mb4_0900_ai_ci
default_authentication_plugin=caching_sha2_password
lower_case_table_names=1
max_connections=80
innodb_buffer_pool_size=128M
performance_schema=OFF
mysqlx=0
secure-file-priv=NULL
log-error="$errorLog"
pid-file="$pidFile"

[client]
port=$port
default-character-set=utf8mb4
"@
    Write-TextUtf8NoBom $ini $iniText

    $alreadyProvisioned = Test-Path -LiteralPath $provisioned
    $alreadyInitialized = Test-Path -LiteralPath $initialized
    if (-not $alreadyProvisioned -and -not $alreadyInitialized) {
        # An interrupted first run can leave a partial data directory behind.
        # It contains no user data, so remove it and let initialization restart.
        $residualFiles = @(Get-ChildItem -LiteralPath $dataDir -Force -ErrorAction SilentlyContinue)
        if ($residualFiles.Count -gt 0) {
            Log "Removing incomplete first-run data directory before retrying initialization."
            $fullDataDir = [System.IO.Path]::GetFullPath($dataDir)
            $fullDataRoot = [System.IO.Path]::GetFullPath($dataRoot)
            if (-not $fullDataDir.StartsWith($fullDataRoot + "\", [System.StringComparison]::OrdinalIgnoreCase)) {
                throw "Refusing to clean an unexpected data path: $fullDataDir"
            }
            [System.IO.Directory]::Delete($fullDataDir, $true)
        }
        New-Item -ItemType Directory -Path $dataDir -Force | Out-Null
        Log "First run: initializing private MySQL 8 data directory."
        # Windows PowerShell 5.1 turns redirected native stderr into error records.
        # Pause "Stop" handling so those progress messages do not abort initialization.
        $previousErrorAction = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            $initLines = & $mysqld "--defaults-file=$ini" "--initialize-insecure" "--console" 2>&1
            $initExitCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $previousErrorAction
        }
        $initText = (@($initLines) | ForEach-Object { $_.ToString() }) -join [Environment]::NewLine
        if (-not [string]::IsNullOrWhiteSpace($initText)) {
            Write-TextUtf8NoBom $initOutputLog ($initText + [Environment]::NewLine)
        }
        if ($initExitCode -ne 0) {
            throw "MySQL initialization failed with exit code $initExitCode. Diagnostic log: $initOutputLog"
        }
        Write-TextUtf8NoBom $initialized "initialized"
        Log "Private MySQL data directory initialized."
    }
    $fresh = -not $alreadyProvisioned

    $serverArgs = "--defaults-file=`"$ini`""
    $serverProcess = Start-Process -FilePath $mysqld -ArgumentList $serverArgs -WindowStyle Hidden -PassThru
    Log "MySQL process started. PID=$($serverProcess.Id)"

    $ready = $false
    for ($i = 0; $i -lt 160; $i++) {
        if ($serverProcess.HasExited) { throw "MySQL exited before becoming ready. See logs\mysql-error.log." }
        $client = $null
        try {
            $client = New-Object System.Net.Sockets.TcpClient
            $client.Connect("127.0.0.1", $port)
            $ready = $true
            break
        } catch {
            Start-Sleep -Milliseconds 250
        } finally {
            if ($client -ne $null) { $client.Close() }
        }
    }
    if (-not $ready) { throw "MySQL did not become ready within 40 seconds." }

    if ($fresh) {
        Log "Provisioning application database and accounts."
        $checkArgs = @(
            "--protocol=TCP", "--host=127.0.0.1", "--port=$port", "--user=root",
            "--default-character-set=utf8mb4", "--execute=SELECT 1"
        )
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
        $previousErrorAction = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        try {
            & $mysql @checkArgs 2>$null | Out-Null
            $passwordlessExitCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $previousErrorAction
        }
        $rootAuthenticated = ($passwordlessExitCode -eq 0)
        $rootPasswordRequired = $false
        if (-not $rootAuthenticated) {
            # A previous first run may have set the root password before it was interrupted.
            $env:MYSQL_PWD = $rootPassword
            $ErrorActionPreference = "Continue"
            try {
                & $mysql @checkArgs 2>$null | Out-Null
                $passwordExitCode = $LASTEXITCODE
            } finally {
                $ErrorActionPreference = $previousErrorAction
            }
            $rootAuthenticated = ($passwordExitCode -eq 0)
            $rootPasswordRequired = $rootAuthenticated
            Log "Private MySQL recovery authentication: empty=$passwordlessExitCode password=$passwordExitCode."
        } else {
            Log "Private MySQL first-run authentication: passwordless mode."
        }
        if (-not $rootAuthenticated) {
            Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
            throw "Could not authenticate the private MySQL administrator during first-run recovery."
        }
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $mysql
        $psi.Arguments = "--protocol=TCP --host=127.0.0.1 --port=$port --user=root --default-character-set=utf8mb4"
        $psi.UseShellExecute = $false
        $psi.CreateNoWindow = $true
        $psi.RedirectStandardInput = $true
        $psi.RedirectStandardError = $true
        if ($rootPasswordRequired) {
            # Pass it explicitly to the child process as well for reliable recovery.
            $psi.EnvironmentVariables["MYSQL_PWD"] = $rootPassword
        }
        $boot = [System.Diagnostics.Process]::Start($psi)
        $sqlText = [System.IO.File]::ReadAllText($bootstrap, [System.Text.Encoding]::UTF8)
        $boot.StandardInput.Write($sqlText)
        $boot.StandardInput.Close()
        $boot.WaitForExit()
        if ($boot.ExitCode -ne 0) {
            $err = $boot.StandardError.ReadToEnd()
            throw "Database provisioning failed: $err"
        }
        Set-Content -LiteralPath $provisioned -Value "provisioned" -Encoding ASCII
        Log "Database provisioning completed."
    }

    $url = "jdbc:mysql://127.0.0.1:$port/xiaoyibang?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
    $propsText = @"
xiaoyibang.db.url=$url
xiaoyibang.db.user=xiaoyibang
xiaoyibang.db.password=$appPassword
"@
    Write-TextUtf8NoBom $props $propsText

    $env:MYSQL_PWD = $rootPassword
    & $mysqladmin --protocol=TCP --host=127.0.0.1 --port=$port --user=root ping 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "MySQL ping failed after startup." }
    Log "MySQL is ready on 127.0.0.1:$port"

    Log "Launching desktop application."
    $appArgs = "-Dxiaoyibang.config=`"$props`" -jar `"$jar`""
    $appProcess = Start-Process -FilePath $java -ArgumentList $appArgs -WorkingDirectory $root -PassThru
    $appProcess.WaitForExit()
    Log "Application closed. ExitCode=$($appProcess.ExitCode)"
    $exitCode = $appProcess.ExitCode
} catch {
    $message = $_.Exception.Message
    Log "ERROR: $message"
    Show-Error("XiaoYiBang could not start.`n`n$message`n`nDetails: $logFile")
    $exitCode = 1
} finally {
    if ($serverProcess -ne $null -or (Get-PrivateMysqlProcesses).Count -gt 0) {
        try {
            if ($env:MYSQL_PWD) {
                & $mysqladmin --protocol=TCP --host=127.0.0.1 --port=$port --user=root shutdown 2>$null | Out-Null
            }
            $deadline = (Get-Date).AddSeconds(12)
            while ((Get-Date) -lt $deadline -and (Get-PrivateMysqlProcesses).Count -gt 0) {
                Start-Sleep -Milliseconds 250
            }
            # mysqld starts a child process on Windows, so clean up every process
            # belonging to this exact portable copy if a graceful stop failed.
            foreach ($dbProcess in (Get-PrivateMysqlProcesses)) {
                Stop-Process -Id $dbProcess.ProcessId -Force -ErrorAction SilentlyContinue
            }
            Log "Private MySQL server stopped."
        } catch {
            Log "Warning while stopping MySQL: $($_.Exception.Message)"
        }
    }
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    if ($null -ne $virtualDrive) {
        try {
            Log "Releasing temporary drive $virtualDrive."
            & $substExe $virtualDrive "/D" 2>$null | Out-Null
        } catch {
            Log "Warning while releasing temporary drive: $($_.Exception.Message)"
        }
    }
}

exit $exitCode
