# Shared only by the build and isolated client checks. No machine paths are stored in Git.
function Resolve-HyperionJdk {
    param([string]$Jdk = $env:JAVA_HOME)
    if (-not $Jdk) {
        $compiler = Get-Command javac.exe -ErrorAction SilentlyContinue
        if ($compiler) { $Jdk = Split-Path (Split-Path $compiler.Source) }
    }
    if (-not $Jdk) { throw 'Set JAVA_HOME to the JDK 25 installation or use -Jdk.' }
    foreach ($tool in 'java', 'javac', 'jar') {
        if (-not (Test-Path -LiteralPath "$Jdk/bin/$tool.exe" -PathType Leaf)) {
            throw "JDK tool missing: $Jdk/bin/$tool.exe. Set JAVA_HOME to JDK 25."
        }
    }
    return (Get-Item -LiteralPath $Jdk).FullName
}

function Resolve-HyperionInstance {
    param([string]$Instance = $env:HYPERION_INSTANCE)
    if (-not $Instance) { throw 'Set HYPERION_INSTANCE to the 26.3 Fabric instance directory or use -Instance.' }
    $folder = Get-Item -LiteralPath $Instance
    $versions = $folder.Parent.FullName
    foreach ($file in "$($folder.FullName)/$($folder.Name).json", "$versions/26.3/26.3.json", "$versions/26.3/26.3.jar") {
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing game file: $file" }
    }
    return $folder.FullName
}
