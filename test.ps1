$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force -Path 'build\test-classes' | Out-Null
$sources = @(
    (Get-ChildItem -Recurse -Filter '*.java' -Path 'src\main\java'),
    (Get-ChildItem -Recurse -Filter '*.java' -Path 'src\test\java')
) | ForEach-Object { $_.FullName }
Write-Host ('Compiling ' + $sources.Count + ' source files...')
& javac -encoding UTF-8 -d 'build\test-classes' $sources
if ($LASTEXITCODE -ne 0) { exit 1 }
Write-Host 'Running tests...'
& java -cp 'build\test-classes' com.example.hair.service.AppointmentServiceMainTest
exit $LASTEXITCODE
