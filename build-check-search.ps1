$ErrorActionPreference = "Stop"

$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$source = Join-Path $scriptRoot "check_search.cpp"
$buildDir = Join-Path $scriptRoot "build"
$output = Join-Path $buildDir "check_search.exe"

if (-not (Test-Path -LiteralPath $source -PathType Leaf)) {
    throw "Source file not found: $source"
}

New-Item -ItemType Directory -Force -Path $buildDir | Out-Null

# Prefer an already configured MSVC developer shell.
$clCommand = Get-Command cl.exe -ErrorAction SilentlyContinue

if ($clCommand) {
    Write-Host "Using compiler from PATH: $($clCommand.Source)"
    & $clCommand.Source /nologo /std:c++17 /EHsc /W4 /DUNICODE /D_UNICODE $source /link ole32.lib "/OUT:$output"
    if ($LASTEXITCODE -ne 0) {
        throw "MSVC compilation failed with exit code $LASTEXITCODE"
    }
}
else {
    # Locate Visual Studio / Build Tools and initialize its x64 environment.
    $programFilesX86 = [Environment]::GetFolderPath("ProgramFilesX86")
    $vswhere = Join-Path $programFilesX86 "Microsoft Visual Studio\Installer\vswhere.exe"

    if (-not (Test-Path -LiteralPath $vswhere)) {
        throw "MSVC compiler was not found in PATH and vswhere.exe is unavailable. Install Visual Studio Build Tools with the Desktop development with C++ workload."
    }

    $vsPath = & $vswhere -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($vsPath)) {
        throw "Visual Studio C++ Build Tools installation was not found."
    }

    $devCmd = Join-Path $vsPath "Common7\Tools\VsDevCmd.bat"
    if (-not (Test-Path -LiteralPath $devCmd)) {
        throw "VsDevCmd.bat not found: $devCmd"
    }

    # Run compilation inside the initialized x64 MSVC environment.
    $command = 'call "{0}" -arch=x64 -host_arch=x64 && cl.exe /nologo /std:c++17 /EHsc /W4 /DUNICODE /D_UNICODE "{1}" /link ole32.lib /OUT:"{2}"' -f $devCmd, $source, $output
    & $env:ComSpec /d /s /c $command

    if ($LASTEXITCODE -ne 0) {
        throw "MSVC compilation failed with exit code $LASTEXITCODE"
    }
}

if (-not (Test-Path -LiteralPath $output -PathType Leaf)) {
    throw "Compilation reported success, but output was not created: $output"
}

Write-Host ""
Write-Host "Build succeeded:"
Get-Item -LiteralPath $output | Select-Object FullName, Length, LastWriteTime
