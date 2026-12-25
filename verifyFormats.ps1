param([Parameter(Mandatory)][string]$Ffmpeg,[string]$Jdk=$env:JAVA_HOME,[switch]$FromSource)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/hyperion/environment.ps1"
$Jdk=Resolve-HyperionJdk $Jdk
$test=Join-Path $PSScriptRoot 'VideoFormats.java'
if(!(Test-Path -LiteralPath $test)){$test=Join-Path $PSScriptRoot 'checks\VideoFormats.java'}
$run=Join-Path $PSScriptRoot ('formats-'+[Guid]::NewGuid().ToString('N'))
New-Item -Path $run -ItemType Directory | Out-Null
$version=(Get-Content "$PSScriptRoot/hyperion/src/main/resources/fabric.mod.json" -Raw | ConvertFrom-Json).version
$lib=Join-Path $PSScriptRoot "hyperion\build\hyperion-$version.jar"
$files=@($test)
if($FromSource){$files+=Join-Path $PSScriptRoot 'hyperion\src\main\java\dev\hyperion\client\MenuVideo.java'}
& "$Jdk\bin\javac.exe" --release 25 -encoding UTF-8 -cp $lib -d $run @files
if($LASTEXITCODE){throw 'Compile failed'}
Push-Location $run
try{
    & "$Jdk\bin\java.exe" "-Dhyperion.ffmpeg=$Ffmpeg" -Xmx128m -cp "$run;$lib" dev.hyperion.client.VideoFormats
    if($LASTEXITCODE){throw 'Video format checks failed'}
}finally{Pop-Location}
