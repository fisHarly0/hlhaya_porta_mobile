#requires -Version 7.0
param(
    [switch]$SelfTest,
    [switch]$Connected,
    [switch]$Offline,
    [string]$BuildRoot,
    [string]$SdkRoot,
    [string]$GradleUserHome,
    [string]$JavaHome,
    [string]$DebugKeystore
)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$root = if ($BuildRoot) { $BuildRoot } elseif ($env:HLHAYA_PORTA_MOBILE_BUILD_ROOT) { $env:HLHAYA_PORTA_MOBILE_BUILD_ROOT } else { Join-Path $repo 'build\android' }
$root=[IO.Path]::GetFullPath($root)
if ($GradleUserHome) { $env:GRADLE_USER_HOME = $GradleUserHome }
if ($SdkRoot) { $env:ANDROID_HOME = $SdkRoot }
elseif (!$env:ANDROID_HOME -and $env:ANDROID_SDK_ROOT) { $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT }
elseif (!$env:ANDROID_HOME -and $env:LOCALAPPDATA) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if ($JavaHome) { $env:JAVA_HOME = $JavaHome }
if (!$env:ANDROID_HOME -or !(Test-Path -LiteralPath $env:ANDROID_HOME)) {
    throw 'Android SDK not found. Set ANDROID_HOME / ANDROID_SDK_ROOT or pass -SdkRoot.'
}
$env:TEMP=$env:TMP="$root\tmp"
foreach($dir in 'tmp','manifest','checks','project-cache','kotlin'){[void][IO.Directory]::CreateDirectory("$root\$dir")}
$gradle=$null
if ($env:GRADLE_USER_HOME) {
    $gradle=(Get-Item "$env:GRADLE_USER_HOME\wrapper\dists\gradle-9.5.0-all\*\gradle-9.5.0\bin\gradle.bat" -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
}
if (!$gradle) {
    $cmd = Get-Command gradle.bat,gradle -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cmd) { $gradle = $cmd.Source }
}
if (!$gradle) { throw 'Gradle 9.5+ not found. Set GRADLE_USER_HOME / -GradleUserHome or add gradle to PATH.' }
foreach($check in 'Core','Archive','Workspace','Protocol','Plaza','History') {
    Copy-Item "$PSScriptRoot\src\test\${check}Checks.java" "$root\checks"
}
$tasks=@('assembleStandardDebug','assembleSelftestDebug','assembleSelftestDebugAndroidTest')
if($Offline){$tasks+='--offline'}
$gradleProps=@(
    "-PportaBuildRoot=$root",
    "-PportaSelftestSrcDir=$root\checks",
    "-Pkotlin.project.persistent.dir=$root\kotlin"
)
$keystore = if ($DebugKeystore) { $DebugKeystore } elseif ($env:PORTA_DEBUG_KEYSTORE) { $env:PORTA_DEBUG_KEYSTORE } else { $null }
if ($keystore) { $gradleProps += "-PportaDebugKeystore=$keystore" }
& $gradle -p $PSScriptRoot --project-cache-dir "$root\project-cache" --max-workers=4 --console=plain @gradleProps @tasks
$tools=Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
if (!(Test-Path -LiteralPath $tools)) {
    $latestTools = Get-ChildItem (Join-Path $env:ANDROID_HOME 'build-tools') -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    if ($latestTools) { $tools = $latestTools.FullName }
}
$cert=$null
foreach($variant in 'standard','selftest'){
    $dir="$root\gradle\outputs\apk\$variant\debug"
    $meta=Get-Content "$dir\output-metadata.json" -Raw | ConvertFrom-Json
    $id=if($variant -eq 'standard'){'com.hlhaya.porta'}else{'com.hlhaya.porta.selftest'}
    if($meta.applicationId -ne $id -or $meta.elements.Count -ne 1){throw "Invalid variant $variant"}
    $apk=Join-Path $dir $meta.elements[0].outputFile
    $sign=& "$tools\apksigner.bat" verify --verbose --print-certs $apk
    foreach($version in 'v2','v3'){
        if(!($sign -match "Verified using $version .*: true")){throw "Missing $version signature"}
    }
    $digest=($sign -match '^Signer #1 certificate SHA-256 digest: ')[0]
    if(!$digest -or ($cert -and $digest -ne $cert)){throw 'Unexpected certificate'}
    $cert=$digest
    $zip=[IO.Compression.ZipFile]::OpenRead($apk)
    $hostFound=$false; $checksFound=$false; $count=0
    try {
        foreach($entry in $zip.Entries | Where-Object FullName -Match '^classes\d*\.dex$'){
            $count++
            $reader=[IO.StreamReader]::new($entry.Open(),[Text.Encoding]::Latin1)
            try {$dex=$reader.ReadToEnd()} finally {$reader.Dispose()}
            if($dex.Contains('Lcom/hlhaya/porta/ui/MainActivity;')){$hostFound=$true}
            if($dex.Contains('Lcom/hlhaya/porta/CoreChecks;')){$checksFound=$true}
            if($variant -eq 'standard' -and $dex -cmatch 'Lcom/hlhaya/porta/(?:[^;/]+Checks|SmokeTest|FrameProbe|PortaSmoke)|porta\.invalid|fixture-only|Landroidx/compose/ui/test/|Lorg/junit/'){
                throw "Test marker in $($entry.FullName): $($Matches[0])"
            }
        }
    } finally {$zip.Dispose()}
    if(!$hostFound -or ($variant -eq 'selftest' -and !$checksFound)){throw 'Invalid DEX content'}
    Copy-Item -LiteralPath $apk -Destination "$root\Porta-$variant-debug.apk" -Force
    Write-Output "PASS $id v2/v3 $count DEX $digest"
}
if($Connected){
    $adb="$env:ANDROID_HOME\platform-tools\adb.exe"
    $device=$env:ANDROID_SERIAL
    if($device -notmatch '^emulator-\d+$'){throw 'Set ANDROID_SERIAL to an isolated emulator'}
    $test=Get-Item "$root\gradle\outputs\apk\androidTest\selftest\debug\*.apk"
    & $adb -s $device install -r "$root\Porta-selftest-debug.apk"
    & $adb -s $device install -r $test.FullName
    & $adb -s $device shell am force-stop com.hlhaya.porta.selftest
    $log=& $adb -s $device shell am instrument -w com.hlhaya.porta.selftest.test/androidx.test.runner.AndroidJUnitRunner
    $log
    if(!($log -match '^OK \([1-9]\d* tests?\)')){throw 'Instrumentation failed'}
}
