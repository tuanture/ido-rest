$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (-not $env:JAVA_HOME) {
        $jdk = Get-ChildItem "$env:LOCALAPPDATA\IDO-dev\jdk21*\bin\java.exe" -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1
        if ($jdk) { $env:JAVA_HOME = $jdk.Directory.Parent.FullName }
    }
    $java = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\java.exe" } else { (Get-Command java.exe).Source }
    $maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($maven) {
        $mvn = $maven.Source
    } else {
        $mvn = Get-ChildItem "$env:ProgramFiles\JetBrains\IntelliJ IDEA*\plugins\maven*\lib\maven3\bin\mvn.cmd" -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
    }
    if (-not $mvn) { throw 'Install Maven 3.9 or add mvn.cmd to PATH.' }

    & $mvn -ntp package
    if ($LASTEXITCODE) { throw 'Maven build failed.' }
    & $java -jar target/ido-rest.jar
} finally {
    Pop-Location
}
