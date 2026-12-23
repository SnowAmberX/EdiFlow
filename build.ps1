# PowerShell 7, JDK 17+, Android SDK Platform 36 and Build Tools 36.0.0.
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME,
    [switch]$Test,
    [switch]$Unsigned
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
Set-Location -LiteralPath $PSScriptRoot
if (!$Sdk) { $Sdk = '.codex-tmp\sdk' }
$tools = Join-Path $Sdk 'build-tools\36.0.0'
$platform = Join-Path $Sdk 'platforms\android-36\android.jar'
$jdkBin = Join-Path $Jdk 'bin'
function Invoke-BuildStep([string]$File, [string[]]$Arguments) {
    & $File @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$File exited with $LASTEXITCODE" }
}
$java = Join-Path $jdkBin 'java.exe'
$javac = Join-Path $jdkBin 'javac.exe'
$src = 'app\src\main'
$pkg = 'java\dev\ediflow'
$out = Join-Path $PSScriptRoot 'build'
$work = Join-Path $PSScriptRoot ('.codex-tmp\build-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Force -Path "$work\classes","$work\gen","$work\dex",$out | Out-Null
try {
    if ($Test) {
        $tests = @(Get-ChildItem -LiteralPath 'app\src\test' -Filter '*.java' -Recurse | ForEach-Object FullName)
        Invoke-BuildStep $javac (@('--release','8','-encoding','UTF-8','-d',"$work\tests","$src\$pkg\FitBudsProtocol.java","$src\$pkg\HeadsetSelection.java","$src\$pkg\A2dpRefresh.java","$src\$pkg\SliderDroplet.java","$src\$pkg\TilePresentation.java","$src\$pkg\TileBatteryCache.java") + $tests)
        foreach ($testFile in $tests) {
            $className = [IO.Path]::GetFileNameWithoutExtension($testFile)
            Invoke-BuildStep $java @('-ea','-cp',"$work\tests","dev.ediflow.$className")
        }
    }
    $aapt = Join-Path $tools 'aapt2.exe'
    Invoke-BuildStep $aapt @('compile','--dir',"$src\res",'-o',"$work\resources.zip")
    Invoke-BuildStep $aapt @('link','-o',"$work\base.apk",'-I',$platform,'--manifest',"$src\AndroidManifest.xml",'--java',"$work\gen","$work\resources.zip")
    $sources = @(Get-ChildItem -LiteralPath "$src\java","$work\gen" -Recurse -Filter '*.java' | ForEach-Object FullName)
    Invoke-BuildStep $javac (@('-source','8','-target','8','-encoding','UTF-8','-bootclasspath',"$platform;$tools\core-lambda-stubs.jar",'-d',"$work\classes") + $sources)
    Invoke-BuildStep "$jdkBin\jar.exe" @('cf',"$work\classes.jar",'-C',"$work\classes",'.')
    Invoke-BuildStep $java @('-cp',"$tools\lib\d8.jar",'com.android.tools.r8.D8','--release','--lib',$platform,'--min-api','33','--output',"$work\dex","$work\classes.jar")
    Invoke-BuildStep "$jdkBin\jar.exe" @('uf',"$work\base.apk",'-C',"$work\dex",'classes.dex')
    Invoke-BuildStep "$tools\zipalign.exe" @('-f','4',"$work\base.apk","$work\aligned.apk")
    if ($Unsigned) {
        Copy-Item -LiteralPath "$work\aligned.apk" -Destination "$out\EdiFlow-unsigned.apk" -Force
        Write-Output "APK: $out\EdiFlow-unsigned.apk"
        return
    }
    $store = Join-Path $PSScriptRoot '.local\debug.keystore'
    # Standard local Android debug signing only. Never use this key for distribution.
    if (!(Test-Path -LiteralPath $store)) {
        New-Item -ItemType Directory -Force -Path (Split-Path $store) | Out-Null
        Invoke-BuildStep "$jdkBin\keytool.exe" @('-genkeypair','-alias','androiddebugkey','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Android Debug,O=Android,C=US','-keystore',$store,'-storepass','android','-keypass','android')
    }
    $signer = "$tools\lib\apksigner.jar"
    Invoke-BuildStep $java @('-jar',$signer,'sign','--ks',$store,'--ks-pass','pass:android','--v4-signing-enabled','false','--out',"$work\app.apk","$work\aligned.apk")
    Invoke-BuildStep $java @('-jar',$signer,'verify','--verbose',"$work\app.apk")
    Copy-Item -LiteralPath "$work\app.apk" -Destination "$out\EdiFlow.apk" -Force
    Write-Output "APK: $out\EdiFlow.apk"
} finally {
    $resolved = (Resolve-Path -LiteralPath $work).Path
    if ($resolved -eq $work -and $resolved.StartsWith("$PSScriptRoot\.codex-tmp\build-")) {
        Remove-Item -LiteralPath $resolved -Force -Recurse
    }
}
