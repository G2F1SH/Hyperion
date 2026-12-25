param([ValidatePattern('^h-[a-z0-9-]+$')][string]$RunName)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/hyperion/environment.ps1"
$instanceRoot=Resolve-HyperionInstance
$mods=Join-Path $PSScriptRoot "$RunName\mods"
New-Item -Path $mods -ItemType Directory | Out-Null
$pt="$instanceRoot/mods/prime-pt-0.1.1.jar"
if(!(Test-Path -LiteralPath $pt)){Copy-Item -LiteralPath "$pt.disabled" -Destination "$mods\prime-pt-0.1.1.jar"}
& "$PSScriptRoot\runH.ps1" -ProbeName NovaCheck -RunName $RunName
