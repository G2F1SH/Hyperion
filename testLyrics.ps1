param([switch]$Network, [string]$Root=$PSScriptRoot)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/hyperion/environment.ps1"
$v=Resolve-HyperionInstance
$j=Join-Path (Resolve-HyperionJdk) 'bin'
$gameRoot=Split-Path (Split-Path $v)
$lib=Join-Path $gameRoot 'libraries'
$gson=(Get-Content "$gameRoot/versions/26.3/26.3.json" -Raw |ConvertFrom-Json).libraries|Where-Object {$_.name -match '^com.google.code.gson:gson:'}|Select-Object -First 1
$version=(Get-Content "$Root/hyperion/src/main/resources/fabric.mod.json" -Raw|ConvertFrom-Json).version
$probe=Join-Path $Root 'NovaLyricsCheck.java'
if(!(Test-Path $probe)){$probe=Join-Path $Root 'checks/NovaLyricsCheck.java'}
$dst="$Root/hyperion/build/test-lyrics"
New-Item $dst -ItemType Directory -Force | Out-Null
$jna=(Get-ChildItem "$lib/net/java/dev/jna" -Recurse -Filter '*5.17.0.jar').FullName
$cp=(@("$Root/hyperion/build/hyperion-$version.jar",$dst,(Join-Path $lib $gson.downloads.artifact.path))+$jna) -join ';'
& "$j\javac.exe" -encoding UTF-8 -proc:none -cp $cp -d $dst $probe
if($LASTEXITCODE){throw 'Compile error'}
$flags=@()
if($Network){$flags+='--network'}
& "$j\java.exe" '--enable-native-access=ALL-UNNAMED' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp $cp dev.hyperion.client.NovaLyricsCheck @flags
if($LASTEXITCODE){throw 'Lyrics failed'}
