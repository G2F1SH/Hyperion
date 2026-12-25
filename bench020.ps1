param([ValidatePattern('^[a-z0-9]+$')][string]$Batch='official',[switch]$Sustained)
$ErrorActionPreference='Stop'
$versions=@('0.1.0-beta.1','0.2.0-beta.1')
foreach($v in $versions){
    $path=Join-Path $PSScriptRoot "hyperion\build\hyperion-$v.jar"
    if(!(Test-Path -LiteralPath $path)){throw "Provide hyperion-$v.jar under hyperion/build"}
}
# Alternate which JVM runs first in each pair to reduce bias from thermal trends.
foreach($i in 1,2,3) {
    $order=if($i -eq 2){@(1,0)}else{@(0,1)}
    foreach($index in $order){
        $v=$versions[$index]
        $id="h-mte-$Batch-$i-$($index+1)"
        $root=Join-Path $PSScriptRoot $id
        if(Test-Path -LiteralPath $root){throw "Already exists $id"}
        Write-Output "START $id $v"
        $probe=if($Sustained){'NovaSustained'}else{'NovaTextPerf'}
        $result=& "$PSScriptRoot\runText.ps1" -BuildVersion $v -RunName $id -ProbeName $probe -NoPT -Bare -Scale 3
        $log=[IO.File]::ReadAllText("$root\test.log")
        if(($result -notcontains 'EXIT 0') -or !$log.Contains("HYPERION_PERF_OK") -or !$log.Contains('Stopping!') -or !$log.Contains('Using graphics backend Vulkan') -or $log -match 'TEST_FAIL|FATAL|AssertionError|Hyperion client integration|Missing glyph|Unable to load font|Game crashed' -or [regex]::Matches($log,'BENCH \w+ median_ns=').Count -ne 10){throw "Incomplete $id"}
        $hash=(Get-FileHash -LiteralPath "$root\mods\hyperion-$v.jar").Hash
        if((Get-FileHash -LiteralPath "$PSScriptRoot\hyperion\build\hyperion-$v.jar").Hash -ne $hash){throw 'Build mismatch'}
        if($v -eq $versions[1] -and !$log.Contains("Modern Text Engine | ModernUI-MC")){throw "MTE not enabled"}
        Get-Content "$root\test.log" | Select-String 'BENCH|HYPERION_PERF_OK' | ForEach-Object {$_.Line}
        Write-Output "PASS $id $hash"
    }
}
Write-Output 'HYPERION_BENCHMARK_OK'
