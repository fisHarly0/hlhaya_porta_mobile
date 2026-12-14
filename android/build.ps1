#requires -Version 7.0
[CmdletBinding()]
param(
    [string]$JavaHome = 'E:\dev\jdk21\jdk-21.0.13.1+2',
    [string]$SdkRoot = ($env:ANDROID_HOME ?? 'E:\dev\android-sdk'),
    [string]$GradleCache = (Join-Path ($env:GRADLE_USER_HOME ?? 'E:\dev\cache\gradle-home') 'caches'),
    [string]$R8 = 'D:\Android Studio\plugins\android\lib\r8.jar',
    [string]$KeyStore = 'E:\dev\cache\android-user\debug.keystore',
    [string]$OutputRoot = 'F:\dev\build\hlhaya_porta_mobile\android',
    [switch]$SelfTest
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
& node (Join-Path $PSScriptRoot '..\scripts\version.mjs')
$platform = Join-Path $SdkRoot 'platforms\android-34\android.jar'
$aapt = if ($env:PORTA_AAPT2) { $env:PORTA_AAPT2 } else { (Get-Item -Path "$GradleCache\8.11.1\transforms\*\transformed\aapt2-8.7.2-12006047-windows\aapt2.exe" | Select-Object -First 1).FullName }
$sig = (Get-Item -Path "$GradleCache\modules-2\files-2.1\com.android.tools.build\apksig\8.7.2\*\apksig-8.7.2.jar" | Select-Object -First 1).FullName
foreach ($path in @($aapt, $sig, $platform, $R8, $KeyStore, "$JavaHome\bin\javac.exe")) {
    if (!$path -or !(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing build input: $path" }
}
$variant = if ($SelfTest) { 'selftest' } else { 'debug' }
$base = Join-Path $OutputRoot ($variant + '-' + [Guid]::NewGuid().ToString('N').Substring(0,8))
foreach ($dir in @('res\drawable-nodpi','classes','dex','sign','tmp')) {
    [void][IO.Directory]::CreateDirectory((Join-Path $base $dir))
}
$env:TEMP = $env:TMP = "$base\tmp"
Copy-Item -LiteralPath "$PSScriptRoot\..\artwork\porta-06-p01.png" -Destination "$base\res\drawable-nodpi\porta.png"
Copy-Item -Path "$PSScriptRoot\src\main\res\*" -Destination "$base\res" -Recurse
$manifest = Get-Content "$PSScriptRoot\src\main\AndroidManifest.xml" -Raw
$sources = @(Get-ChildItem "$PSScriptRoot\src\main\java" -File -Filter '*.java' -Recurse)
if ($SelfTest) {
    # 独立包名，安装测试版也不会访问正式应用的数据。
    $manifest = $manifest.Replace('package="com.hlhaya.porta"', 'package="com.hlhaya.porta.selftest"')
    $manifest = $manifest.Replace('android:name=".MainActivity"', 'android:name="com.hlhaya.porta.MainActivity"')
    $manifest = $manifest.Replace('</manifest>','<instrumentation android:name="com.hlhaya.porta.SmokeTest" android:targetPackage="com.hlhaya.porta.selftest" /></manifest>')
    $sources += Get-ChildItem "$PSScriptRoot\src\test" -File -Filter '*.java' -Recurse
}
[IO.File]::WriteAllText("$base\AndroidManifest.xml",$manifest,[Text.UTF8Encoding]::new($false))
& $aapt compile --dir "$base\res" -o "$base\res.zip"
& $aapt link -I $platform --manifest "$base\AndroidManifest.xml" -o "$base\unsigned.apk" "$base\res.zip"
& "$JavaHome\bin\javac.exe" -encoding UTF-8 --release 8 -classpath $platform -d "$base\classes" $sources.FullName
& "$JavaHome\bin\jar.exe" cf "$base\app.jar" -C "$base\classes" .
& "$JavaHome\bin\java.exe" -cp $R8 com.android.tools.r8.D8 --min-api 26 --lib $platform --output "$base\dex" "$base\app.jar"
$zip = [IO.Compression.ZipFile]::Open("$base\unsigned.apk", 'Update')
try {
    [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,"$base\dex\classes.dex",'classes.dex')
} finally { $zip.Dispose() }
& "$JavaHome\bin\javac.exe" -encoding UTF-8 -cp $sig -d "$base\sign" "$PSScriptRoot\tools\DebugSigner.java"
$versionName = ([xml]$manifest).manifest.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
if ($versionName -cnotmatch '^\d+\.\d+\.\d+(?:-(?:dev|alpha|beta|rc)\.[1-9]\d*)?$') { throw 'Invalid Android version name' }
$apk = "$base\Porta-$versionName-$variant.apk"
& "$JavaHome\bin\java.exe" -cp "$base\sign;$sig" DebugSigner $KeyStore "$base\unsigned.apk" $apk
& $aapt dump badging $apk | Select-String '^package:|^sdkVersion|^targetSdkVersion|^uses-permission|^launchable-activity'
Get-FileHash -LiteralPath $apk | Format-List Path,Hash
