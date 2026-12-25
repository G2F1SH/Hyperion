param([ValidatePattern('^h-[a-z0-9-]+$')][string]$RunName)
$ErrorActionPreference='Stop'
foreach($step in 'SAVE','LOAD'){
    $result=& "$PSScriptRoot/runH.ps1" -NoPT -Bare -ProbeName NovaRestart -RunName $RunName -KeepOptions:($step -eq 'LOAD')
    $log=Get-Content "$PSScriptRoot/$RunName/test.log" -Raw
    if(!($result -contains 'EXIT 0') -or !$log.Contains("HYPERION_RESTART_${step}_OK") -or $log -match 'TEST_FAIL|AssertionError|FATAL|Hyperion client integration'){throw "Reload failed $step"}
    Copy-Item -LiteralPath "$PSScriptRoot/$RunName/test.log" -Destination "$PSScriptRoot/$RunName/$step.log"
    Write-Output "PASS $step"
}
