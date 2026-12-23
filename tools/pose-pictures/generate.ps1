# Makes the pose pictures with Codex CLI (Windows). Options: see generate.py.
#   powershell -ExecutionPolicy Bypass -File generate.ps1 --sample
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$python = $null
foreach ($name in "py", "python", "python3") {
    $found = Get-Command $name -ErrorAction SilentlyContinue
    # Windows has a "python" that only opens the Microsoft Store; one that answers is a real one
    if ($found -and ("$(& $name --version 2>$null)" -like "Python 3*")) { $python = $name; break }
}
if (-not $python) {
    Write-Host "Python 3 is not installed. Run: winget install Python.Python.3.12"
    exit 1
}
& $python (Join-Path $here "generate.py") @args
exit $LASTEXITCODE
