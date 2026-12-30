$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$port = if ($args.Count -ge 1) { $args[0] } else { '8080' }
New-Item -ItemType Directory -Force -Path 'build\classes' | Out-Null
$sources = Get-ChildItem -Recurse -Filter '*.java' -Path 'src\main\java' | ForEach-Object { $_.FullName }
Write-Host ('Compiling ' + $sources.Count + ' source files...')
& javac -encoding UTF-8 -d 'build\classes' $sources
if ($LASTEXITCODE -ne 0) { exit 1 }
Write-Host ('Starting service on port ' + $port + '...')
& java -cp 'build\classes' com.example.hair.HairAppointmentApplication $port
