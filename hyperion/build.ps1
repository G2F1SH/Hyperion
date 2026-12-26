#requires -Version 7.0
param([string]$Instance=$env:HYPERION_INSTANCE,[string]$Jdk=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/environment.ps1"
$Instance=Resolve-HyperionInstance $Instance
$Jdk=Resolve-HyperionJdk $Jdk
$langRoot=Join-Path $PSScriptRoot 'src\main\resources\assets\hyperion\lang'
$expected=Get-Content -Raw -Encoding utf8 -LiteralPath "$langRoot/en_us.json" | ConvertFrom-Json -AsHashtable
foreach($code in 'zh_cn','en_us','en_gb','fr_fr','ru_ru'){
    $local=Get-Content -Raw -Encoding utf8 -LiteralPath "$langRoot/$code.json" | ConvertFrom-Json -AsHashtable
    $keys=@($local.Keys | Where-Object {$_ -match '^(hyperion\.|key\.hyperion\.)'})
    if(Compare-Object @($expected.Keys) $keys -CaseSensitive){throw "Unexpected translation keys in $code"}
    foreach($id in $expected.Keys){
        $v=$local[$id]
        if([string]::IsNullOrWhiteSpace($v) -or [regex]::Matches($v,'%s').Count -ne [regex]::Matches($expected[$id],'%s').Count){throw "Missing value or argument in $code $id"}
        if($code -ne 'zh_cn' -and $v -match '[\u3400-\u9fff]'){throw "Untranslated label in $code $id"}
    }
}
Write-Output "Validated $($expected.Count) translations per locale"
$game=Get-HyperionGame $Instance
$lib=Join-Path $game.Root 'libraries'
$loaderVersion=$game.LoaderVersion
Write-Output "Building for Minecraft $($game.Version), Fabric Loader $loaderVersion, $(Split-Path -Leaf $game.Api)"
$out=Join-Path $PSScriptRoot ('build\stage-'+[Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $out -Force | Out-Null
$cp=@($game.Jar,"$lib\net\fabricmc\fabric-loader\$loaderVersion\fabric-loader-$loaderVersion.jar")
# Compile against MixinExtras supplied at runtime by Fabric Loader.
$loaderZip=[IO.Compression.ZipFile]::OpenRead($cp[1])
try{
    $extras=$loaderZip.Entries | Where-Object { $_.FullName -like 'META-INF/jars/mixinextras-fabric-*.jar' } | Select-Object -First 1
    if(!$extras){throw 'Fabric Loader is missing MixinExtras'}
    $extrasPath=Join-Path "$PSScriptRoot\build" $extras.Name
    [IO.Compression.ZipFileExtensions]::ExtractToFile($extras,$extrasPath,$true)
    $cp+=$extrasPath
}finally{$loaderZip.Dispose()}
foreach($entry in $game.Loader.libraries){
 if($entry.name -like 'org.ow2.asm:*'){
  $parts=$entry.name.Split(':')
  $cp+=Join-Path $lib ("org\ow2\asm\{0}\{1}\{0}-{1}.jar" -f $parts[1],$parts[2])
 }
 if($entry.name -like 'net.fabricmc:sponge-mixin:*'){
  $mixin=$entry.name.Split(':')[2]
  $cp+=Join-Path $lib "net\fabricmc\sponge-mixin\$mixin\sponge-mixin-$mixin.jar"
 }
}
foreach($l in $game.Meta.libraries){if($l.downloads.artifact.path){$file=Join-Path $lib $l.downloads.artifact.path;if(Test-Path $file){$cp+=$file}}}
$zip=[IO.Compression.ZipFile]::OpenRead($game.Api)
try{foreach($e in $zip.Entries){
 if($e.Name -match '^fabric-(api-base|key-mapping-api-v1|lifecycle-events-v1|screen-api-v1|rendering-v1)-.*\.jar$'){
  $d=Join-Path "$PSScriptRoot\build" $e.Name
  [IO.Compression.ZipFileExtensions]::ExtractToFile($e,$d,$true)
  $cp+=$d
 }
}}finally{$zip.Dispose()}
$target=if($game.Version -eq '26.3'){'26.3'}else{'26.4'}
$src=(Get-ChildItem -LiteralPath "$PSScriptRoot/src/main/java","$PSScriptRoot/src/mc$target/java" -Recurse -Filter '*.java').FullName
& "$Jdk\bin\javac.exe" '-J-Duser.language=en' -proc:none --release 25 -encoding UTF-8 -cp ($cp -join ';') -d $out @src
if($LASTEXITCODE){throw "Compile failed"}
Copy-Item "$PSScriptRoot\src\main\resources\*" -Destination $out -Recurse -Force
$mod=Get-Content -Raw -LiteralPath "$out/fabric.mod.json" | ConvertFrom-Json
if($target -eq '26.3'){
    $mod.depends.minecraft='26.3'
}else{
    Copy-Item "$PSScriptRoot/src/mc$target/resources/*" -Destination $out -Recurse -Force
    $mod.mixins+='hyperion.voxlumen.mixins.json'
}
$mod | ConvertTo-Json -Depth 10 | Set-Content -Encoding utf8NoBOM -LiteralPath "$out/fabric.mod.json"
$jarPath="$PSScriptRoot\build\hyperion-$($mod.version)+mc$target.jar"
& "$Jdk\bin\jar.exe" --create --file $jarPath -C $out .
if($LASTEXITCODE){throw "Packaging failed"}
Write-Output $jarPath
