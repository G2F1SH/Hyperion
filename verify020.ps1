param([ValidatePattern('^[a-z0-9]+$')][string]$Batch='rc',[string[]]$Only=@(),[switch]$Network)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/hyperion/environment.ps1"
$instanceRoot=Resolve-HyperionInstance
$runs=@(
    @('mte','NovaMte','MTE','HYPERION_MTE_OK'),
    @('rim','NovaRim','Bare3','HYPERION_RIM_OK'),
    @('jade','NovaJade','Jade','HYPERION_JADE_OK'),
    @('online','NovaOnline','Online','HYPERION_ONLINE_OK'),
    @('mtegl','NovaMte','GL','HYPERION_MTE_OK'),
    @('rimgl','NovaRim','GL','HYPERION_RIM_OK'),
    @('jadegl','NovaJade','JadeGL','HYPERION_JADE_OK'),
    @('survival','NovaWorld','All','WORLD_TEST_OK'),
    @('video','NovaVideo','Video','HYPERION_VIDEO_OK'),
    @('flow','NovaFlow','Video','HYPERION_FLOW_OK'),
    @('worldlang','NovaWorldLang','WorldLanguages','HYPERION_WORLD_LANG_OK'),
    @('lang','NovaLang','Languages','HYPERION_LANG_OK'),
    @('world','NovaInterop','All','WORLD_INTEROP_OK'),
    @('visual','NovaVisuals','Visual','WORLD_VISUAL_OK'),
    @('bare','NovaGroups','Bare','HYPERION_GROUPS_OK'),
    @('music','NovaMusic','Bare','WORLD_TEST_OK'),
    @('prime','NovaCheck','Prime','PANEL_TEST_OK'),
    @('keys','NovaBindings','All','HYPERION_BINDINGS_OK'),
    @('full','NovaCompat','All','HYPERION_COMPAT_OK'),
    @('circle','NovaInterop','Circle','WORLD_INTEROP_OK'),
    @('lite','NovaVisuals','Bare','WORLD_VISUAL_OK'),
    @('mini','NovaCompat','Mini','HYPERION_COMPAT_OK'),
    @('atlas','NovaCompat','World','HYPERION_COMPAT_OK'),
    @('jei','NovaCompat','Jei','HYPERION_COMPAT_OK'),
    @('nogui','NovaCompat','NoGui','HYPERION_COMPAT_OK'),
    @('home','NovaHome','All','HYPERION_HOME_OK'),
    @('detail','NovaDetail','All','HYPERION_DETAIL_OK'),
    @('bedrock','NovaBedrock','All','HYPERION_BEDROCK_OK'),
    @('tips','NovaTips','Visual','HYPERION_TIPS_OK'),
    @('edges','NovaEdges','Visual','HYPERION_EDGES_OK'),
    @('scroll','NovaScroll','Scroll','HYPERION_SCROLL_OK')
)
if(!(Test-Path -LiteralPath "$PSScriptRoot/clip341.mp4")){throw 'Missing silent test clip'}
$source=(Get-FileHash "$PSScriptRoot/hyperion/build/hyperion-0.2.0-beta.1.jar").Hash
$failed=@()
foreach($case in $runs){
    $id,$probe,$set,$marker=$case
    if($Only.Count -and $id -notin $Only){continue}
    if($set -eq 'Online' -and !$Network){continue}
    Write-Output ("START {0} {1}" -f $id,(Get-Date -Format 'HH:mm:ss'))
    $name="h-beta020-$Batch-$id"
    $root=Join-Path $PSScriptRoot $name
    if(Test-Path -LiteralPath $root){throw "Test path exists $name"}
    $result=switch($set){
        'MTE' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3 -WithJade}
        'Bare3' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Bare -Scale 3}
        'Jade' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -Scale 3 -WithJade}
        'JadeGL' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3 -Backend opengl -WithJade}
        'Online' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3 -WithJade}
        'GL' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3 -Backend opengl}
        'Video' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3}
        'WorldLanguages' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 3}
        'Scroll' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 2}
        'Languages' {
            $pt="$instanceRoot/mods/prime-pt-0.1.1.jar.disabled"
            if(Test-Path -LiteralPath $pt){
                New-Item -Path "$root/mods" -ItemType Directory | Out-Null
                Copy-Item -LiteralPath $pt -Destination "$root/mods/prime-pt-0.1.1.jar"
            }
            & "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -Scale 3 -WithJade
        }
        'Prime' {& "$PSScriptRoot/runPrimeTest.ps1" -RunName $name}
        'Bare' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -Bare -NoPT}
        'Circle' {& "$PSScriptRoot/runCircle33.ps1" -RunName $name -Scale 2}
        'Visual' {& "$PSScriptRoot/runH.ps1" -RunName $name -ProbeName $probe -NoPT -Scale 4 -W 1920 -H 1080}
        default {& "$PSScriptRoot/runCompat.ps1" -RunName $name -ProbeName $probe -Set $set}
    }
    if(!(Test-Path -LiteralPath "$root/test.log")){$result;throw "Missing test log for $id"}
    $log=Get-Content -Raw -LiteralPath "$root/test.log"
    if(!($result -contains 'EXIT 0') -or !$log.Contains($marker) -or !$log.Contains("Stopping!") -or $log -match 'TEST_FAIL|AssertionError|FATAL|Hyperion client integration|Error loading class.*(xaero|snownee.jade)|Missing glyph|Unable to load font|Game crashed' -or (Get-FileHash "$root/mods/hyperion-0.2.0-beta.1.jar").Hash -ne $source){
        $failed+=$id
        Write-Warning "FAILED $name"
        Select-String -LiteralPath "$root/test.log" -Pattern 'TEST_FAIL|AssertionError|FATAL|Hyperion client integration|Error loading class.*(xaero|snownee.jade)|Missing glyph|Unable to load font|Game crashed' | Select-Object -First 4
    }else{
        if($set -like '*GL' -and !$log.Contains('Using graphics backend OpenGL')){throw "Not OpenGL $name"}
        if($id -in 'rim','rimgl'){
            & python "$PSScriptRoot/checkRim.py" "$root/screenshots"
            if($LASTEXITCODE){throw "Pixel comparison failed $name"}
        }
        if($id -in 'jade','jadegl'){
            & python "$PSScriptRoot/checkJade.py" "$root/screenshots"
            if($LASTEXITCODE){throw "Jade frame comparison failed $name"}
        }
        if($id -eq 'flow'){
            $static=(Get-FileHash "$root/screenshots/still.png").Hash
            if((Get-FileHash "$root/screenshots/still2.png").Hash -ne $static -or (Get-FileHash "$root/screenshots/global.png").Hash -eq $static -or
              (Get-FileHash "$root/screenshots/a.png").Hash -eq (Get-FileHash "$root/screenshots/b.png").Hash){throw 'Motion mismatch'}
        }
        Write-Output "PASS $name $marker"
    }
}
if($failed.Count){throw "Failed tests: $failed"}
Write-Output "HYPERION_MATRIX_OK $source"
