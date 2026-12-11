param(
    [ValidateSet('all', 'tests', 'apk')][string]$Mode = 'all',
    [switch]$Lint,
    [switch]$Online
)

$ErrorActionPreference = 'Stop'
$projectDirectory = $PSScriptRoot

$buildJava = $env:JAVA_HOME
if (-not $buildJava -or -not (Test-Path -LiteralPath (Join-Path $buildJava 'bin\javac.exe'))) {
    $buildJava = Join-Path $env:USERPROFILE '.jdks\jbr-21.0.11'
}
if (-not (Test-Path -LiteralPath (Join-Path $buildJava 'bin\javac.exe'))) {
    throw 'Définissez JAVA_HOME vers un JDK 17 ou 21.'
}
$env:JAVA_HOME = $buildJava

$buildTasks = @(switch ($Mode) {
    'tests' { @('testDebugUnitTest') }
    'apk' { @('assembleRelease') }
    default { @('testDebugUnitTest', 'assembleRelease') }
})
if ($Lint) {
    # Le cache Gradle de la machine de développement ne contient pas le moteur
    # lint attendu par AGP ; ce contrôle se fait en CI ou avec une connexion.
    $buildTasks += 'lintRelease'
}

$gradleArguments = @($buildTasks)
if (-not $Online) {
    $gradleArguments += '--offline'
}

Push-Location $projectDirectory
try {
    & .\gradlew.bat @gradleArguments --console=plain
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}
