param(
    [ValidatePattern('^h-[a-z0-9-]+$')][string]$RunName,
    [string]$ProbeName='NovaCompat',
    [ValidateSet('All','Mini','World','Jei','NoGui','Installed','Beta')][string]$Set='All',
    [int]$Scale=3,[int]$W=1440,[int]$H=900,
    [string]$Libraries="$PSScriptRoot\compat",
    [switch]$KeepOptions
)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/hyperion/environment.ps1"
$instanceRoot=Resolve-HyperionInstance
if(!$RunName){throw 'Name required'}
$mods=Join-Path $PSScriptRoot "$RunName\mods"
New-Item -Path $mods -ItemType Directory | Out-Null
if($Set -ne 'Installed'){
    $names=@()
    if($Set -in 'All','Mini','Beta'){$names+='xaerominimap-fabric-26.3-26.6.3.jar'}
    if($Set -in 'All','World','Beta'){$names+='xaeroworldmap-fabric-26.3-1.47.3.jar'}
    if($Set -in 'All','Jei','NoGui','Beta'){
        if($Set -eq 'Beta'){$names+='jei-26.3-fabric-31.25.0.136.jar'}
        else{$names+='jei-26.3-fabric-31.24.0.132.jar'}
        $names+='mezz_config-26.3-fabric-0.7.6.jar'
        if($Set -ne 'NoGui'){$names+='mezz_config_gui-26.3-fabric-mc26.3-0.6.6.jar'}
    }
    foreach($file in $names){
        $source=Join-Path $Libraries $file
        if(!(Test-Path -LiteralPath $source)){
            $source=Join-Path "$instanceRoot/mods" $file
        }
        Copy-Item -LiteralPath $source -Destination $mods
    }
}
& "$PSScriptRoot\runH.ps1" -ProbeName $ProbeName -RunName $RunName -NoPT -Scale $Scale -W $W -H $H -Installed:($Set -eq 'Installed') -SkipCompat:($Set -ne 'Installed') -KeepOptions:$KeepOptions -WithJade:($Set -eq 'All')
