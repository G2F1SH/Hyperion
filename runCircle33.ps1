param([ValidatePattern('^h-[a-z0-9-]+$')][string]$RunName,[int]$Scale=3)
$ErrorActionPreference='Stop'
$path=Join-Path $PSScriptRoot $RunName
if(Test-Path -LiteralPath $path){throw 'Choose a fresh test directory'}
$config=New-Item -ItemType Directory -Path "$path\config\xaero\minimap\profiles"
@('minimap_shape = 1','minimap_frame = 1','minimap_centered_when_enlarged = true') | Set-Content -LiteralPath "$($config.FullName)\default.cfg" -Encoding utf8NoBOM
& "$PSScriptRoot\runH.ps1" -ProbeName NovaInterop -RunName $RunName -Scale $Scale -NoPT
