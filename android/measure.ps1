#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9.:_-]+$')][string]$Serial,
    [string]$SdkRoot,
    [string]$OutputRoot
)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
if (!$SdkRoot) {
    $SdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME }
               elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT }
               elseif ($env:LOCALAPPDATA) { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
               else { throw 'Android SDK not found. Set ANDROID_HOME / ANDROID_SDK_ROOT or pass -SdkRoot.' }
}
if (!$OutputRoot) {
    $base = if ($env:HLHAYA_PORTA_MOBILE_BUILD_ROOT) { $env:HLHAYA_PORTA_MOBILE_BUILD_ROOT } else { Join-Path $repo 'build\android' }
    $OutputRoot = Join-Path $base 'measure'
}
$adb=Join-Path $SdkRoot 'platform-tools\adb.exe'
$id='com.hlhaya.porta.selftest'
$runner="$id/com.hlhaya.porta.SmokeTest"
if ((& $adb -s $Serial get-state) -ne 'device') {throw '指定的测试设备未就绪'}
$info=& $adb -s $Serial shell dumpsys package $id
$expected=(Get-Content -Raw (Join-Path $PSScriptRoot '..\versions.json') | ConvertFrom-Json).android[-1]
if (!($info -match ('^\s*versionName='+[regex]::Escape($expected.version)+'\s*$')) -or !($info -match ('^\s*versionCode='+$expected.build+'\b'))) {throw '请先安装本轮独立自测包'}
if ((& $adb -s $Serial shell settings get global animator_duration_scale) -notmatch '^(1(\.0+)?|null)$') {
    throw '本测试按系统动画倍率 1 倍采集，当前倍率与对照组不同。未更改设备设置。'
}
$dir=Join-Path $OutputRoot ('probe-'+[Guid]::NewGuid().ToString('N').Substring(0,8))
[void][IO.Directory]::CreateDirectory($dir)
foreach ($mode in 6,7,8) {
    $raw=& $adb -s $Serial shell am instrument -w -e reader $mode $runner
    if ($mode -eq 8) {
        $report=$raw | Select-String -Pattern 'result=SCROLL PASS'
        if (!$report) {throw "回读测试失败 $($raw | Select-String 'result=FAIL')"}
        $report.Line | Tee-Object -FilePath "$dir\scroll.txt"
    } else {
        if (!($raw -match 'result=FRAMES PASS')) {throw "采集失败 $($raw | Select-String 'result=FAIL')"}
        $path=Join-Path $dir "scene-$mode.csv"
        $raw | Where-Object {$_ -match '^PORTA_FRAME,(control|opening|scroll|stream),[0-9,-]+$'} |
            Set-Content -LiteralPath $path -Encoding ascii
        node "$PSScriptRoot\..\scripts\read-probe.mjs" $path | Tee-Object -FilePath "$dir\summary.txt" -Append
    }
}
"采样目录 $dir"
