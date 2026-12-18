$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
if (-not $env:JAVA_HOME) {
    foreach ($jdk in @('D:\android\jbr', "$env:ProgramFiles\Android\Android Studio\jbr")) {
        if (Test-Path (Join-Path $jdk 'bin\java.exe')) { $env:JAVA_HOME = $jdk; break }
    }
}
$tmp = Join-Path $PWD 'build'
[IO.Directory]::CreateDirectory($tmp) | Out-Null
$env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS `"-Djava.io.tmpdir=$tmp`" `"-Djdk.net.unixdomain.tmpdir=$tmp\no-uds-missing`""
$run = [guid]::NewGuid().ToString('N')
$dir = Join-Path $PSScriptRoot "data\verify-$run"
$port = Join-Path $dir 'port'
$node = (Get-Command node.exe).Source
$server = Start-Process -WindowStyle Hidden -FilePath $node -ArgumentList @('backend/verify-server.js',$run) -WorkingDirectory $PWD.Path -PassThru
try {
    for ($i=0; $i -lt 200; $i++) {
        if ($server.HasExited) { throw 'May chu kiem thu khong khoi dong duoc.' }
        if ((Test-Path -LiteralPath $port) -and (Get-Content -LiteralPath $port -Raw)) { break }
        Start-Sleep -Milliseconds 100
    }
    $env:NT118_TEST_PORT = Get-Content -LiteralPath $port -Raw
    if ($env:NT118_TEST_PORT -notmatch '^\d{1,5}$') { throw 'Cong kiem thu khong hop le.' }
    & .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=2 --no-configuration-cache --no-build-cache --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Gradle khong thanh cong.' }
    $count = 0
    foreach ($file in Get-ChildItem 'app/build/test-results/testDebugUnitTest/TEST-*.xml') {
        [xml]$report = Get-Content $file.FullName -Raw -Encoding UTF8
        $suite = $report.testsuite
        if ([int]$suite.skipped + [int]$suite.failures + [int]$suite.errors -gt 0) { throw $suite.name }
        $count += [int]$suite.tests
    }
    if ($count -lt 6) { throw 'Chua chay du kiem thu Android.' }
    Write-Output "Android: $count/$count. APK: app\build\outputs\apk\debug\app-debug.apk"
} finally {
    if (Test-Path -LiteralPath $dir) { New-Item -ItemType File -Path (Join-Path $dir 'stop') -Force | Out-Null }
    if (-not $server.WaitForExit(10000)) { throw 'May chu kiem thu chua dung.' }
    if ($server.ExitCode -ne 0 -or (Test-Path -LiteralPath $dir)) { throw 'Chua don xong du lieu tam.' }
}
