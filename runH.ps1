param([ValidatePattern('^[A-Za-z0-9]+$')][string]$ProbeName='NovaMusic',[int]$Scale=0,[int]$W=1440,[int]$H=900,[string]$Backend="vulkan",[ValidatePattern('^h-[a-z0-9-]+$')][string]$RunName='h-check',[switch]$NoPT,[switch]$Bare,[switch]$KeepOptions,[switch]$Installed,[switch]$SkipCompat,[switch]$WithJade)
$ErrorActionPreference='Stop'
# Do not request keyboard focus for an isolated test client.
$env:SDL_WINDOW_ACTIVATE_WHEN_SHOWN='0'
$env:SDL_WINDOW_ACTIVATE_WHEN_RAISED='0'
$probeSource=Join-Path $PSScriptRoot "checks\$ProbeName.java"
if(!(Test-Path -LiteralPath $probeSource -PathType Leaf)){
 $probeSource=Join-Path $PSScriptRoot "$ProbeName.java"
}
if(!(Test-Path -LiteralPath $probeSource -PathType Leaf)){throw "Missing test source for $ProbeName"}
. "$PSScriptRoot/hyperion/environment.ps1"
$v=Resolve-HyperionInstance
$j=Join-Path (Resolve-HyperionJdk) 'bin'
$gameRoot=Split-Path (Split-Path $v)
$lib=Join-Path $gameRoot 'libraries'
$run=Join-Path $PSScriptRoot $RunName
$probe="$run\probe"
New-Item -ItemType Directory -Path $probe,"$run\mods" -Force | Out-Null
$cp=@()
foreach($l in (Get-Content "$v/$(Split-Path -Leaf $v).json" -Raw | ConvertFrom-Json).libraries){
 $s=$l.name.Split(':')
 $cp+=Join-Path $lib ($s[0].Replace('.','\')+'\'+$s[1]+'\'+$s[2]+'\'+$s[1]+'-'+$s[2]+'.jar')
}
foreach($l in (Get-Content "$gameRoot/versions/26.3/26.3.json" -Raw | ConvertFrom-Json).libraries){
 if($l.downloads.artifact.path -and $l.name -notmatch 'natives-(linux|macos|windows-arm64|windows-x86)|org.ow2.asm:'){
  $f=Join-Path $lib $l.downloads.artifact.path
  if(Test-Path $f){$cp+=$f}
 }
}
$cp+="$gameRoot/versions/26.3/26.3.jar"
$version=(Get-Content -Raw -LiteralPath "$PSScriptRoot\hyperion\src\main\resources\fabric.mod.json" | ConvertFrom-Json).version
$jar="$PSScriptRoot\hyperion\build\hyperion-$version.jar"
$compile=$cp+@($jar,"$v\mods\prime-pt-0.1.1.jar","$PSScriptRoot\hyperion\build\*")
& "$j\javac.exe" '-J-Duser.language=en' -proc:none -encoding UTF-8 -cp ($compile -join ';') -d $probe $probeSource
if($LASTEXITCODE){throw 'test compile'}
('{"schemaVersion":1,"id":"paneltest","version":"1.0.0","name":"Panel probe","environment":"client","entrypoints":{"client":["dev.hyperion.client.'+$ProbeName+'" ]},"depends":{"hyperion":"*"}}') | Set-Content "$probe\fabric.mod.json" -Encoding utf8NoBOM
& "$j\jar.exe" --create --file "$run\mods\probe.jar" -C $probe .
Get-ChildItem "$v\mods" -Filter '*.jar' | Where-Object {
 $_.Name -notlike 'primept-oneconfig*' -and ($Installed -or $_.Name -notlike 'hyperion*') -and
 (!$NoPT -or $_.Name -notlike 'prime-pt-*') -and (!$Bare -or $_.Name -like 'fabric-api-*') -and
 (!$SkipCompat -or $_.Name -notmatch '^(xaerominimap-|xaeroworldmap-|jei-|mezz_config[_-]|.*Jade-mc)')
} | ForEach-Object {Copy-Item -LiteralPath $_.FullName -Destination "$run\mods" -Force}
if($WithJade){
    $jadeName='Jade-mc26.3-Fabric-26.3.5.jar'
    $jade=Join-Path $PSScriptRoot "compat\$jadeName"
    if(!(Test-Path -LiteralPath $jade)){$jade=Join-Path $v "mods\$jadeName"}
    if((Get-FileHash -LiteralPath $jade).Hash -ne '4899D6C60AFA2AF859B3A7E0824D0EF6B404F26458F831E3D877FAA36BE9AF1C'){throw 'Missing expected Jade 26.3.5 binary'}
    Copy-Item -LiteralPath $jade -Destination "$run\mods\$jadeName" -Force
}
if(!$Installed){Copy-Item -LiteralPath $jar -Destination "$run\mods" -Force}
if(!$KeepOptions){
@("version:5023","guiScale:$Scale",'lang:zh_cn','onboardAccessibility:false','pauseOnLostFocus:false',('preferredGraphicsBackend:"'+$Backend+'"'),'graphicsPreset:"custom"','maxFps:80','mipmapLevels:1','renderDistance:4','simulationDistance:5','tutorialStep:none','soundCategory_master:0.0') | Set-Content "$run\options.txt" -Encoding utf8NoBOM
}
Push-Location $run
try{
$argsList=@('-XX:StackShadowPages=32','--add-exports','java.base/jdk.internal.misc=ALL-UNNAMED',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$run/natives/lwjgl","-Djna.tmpdir=$run/natives/jna","-Dio.netty.native.workdir=$run/natives/netty",'-Xmx2304M','-XX:ActiveProcessorCount=4','-XX:ErrorFile=hs_err_pid%p.log','--enable-native-access=ALL-UNNAMED','-Dfile.encoding=UTF-8','-Dfabric.gameVersion=26.3','-cp',($cp -join ';'),'net.fabricmc.loader.impl.launch.knot.KnotClient','--gameDir',$run,'--version','26.3','--assetsDir',"$gameRoot/assets",'--assetIndex','34','--username','PanelTest','--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy','--width',[string]$W,'--height',[string]$H)
$argsList | ForEach-Object {'"'+$_.Replace('\','/')+'"'} | Set-Content "$run\args.txt" -Encoding utf8NoBOM
& "$j\java.exe" '@args.txt' *> "$run\test.log"
}finally{Pop-Location}
Write-Output "EXIT $LASTEXITCODE"
Select-String -Path "$run\test.log" -Pattern "CHECK |TEST_FAIL|Using graphics backend|PANEL_TEST|GLASS_|WORLD_|FILM_|Stopping!|FATAL|AssertionError|HYPERION_|Hyperion client integration|Unable to load font|Missing glyph|primept_oneconfig/ui"
