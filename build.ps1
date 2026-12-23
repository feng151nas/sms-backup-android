# 一键编译「短信备份」APK（纯命令行，无需 Android Studio / Gradle）
# 依赖：C:\Android\jdk\jdk-17.0.21.1+2、C:\Android\Sdk（platforms\android-35、build-tools\35.0.0）
# 注意：aapt2 不认中文路径，统一在 C:\Android\build\smsbackup 下编译，最后把 APK 拷回脚本所在目录
$ErrorActionPreference = 'Stop'

$root  = Split-Path -Parent $MyInvocation.MyCommand.Path
$env:JAVA_HOME = 'C:\Android\jdk\jdk-17.0.21.1+2'
$sdk   = 'C:\Android\Sdk'
$bt    = Join-Path $sdk 'build-tools\35.0.0'
$plat  = Join-Path $sdk 'platforms\android-35\android.jar'

$stage = 'C:\Android\build\smsbackup'
$ks    = 'C:\Android\keys\smsbackup-release.jks'
$ksPass  = 'smsbackup2026'
$ksAlias = 'smsbackup'

if (Test-Path $stage) { Remove-Item $stage -Recurse -Force }
New-Item -ItemType Directory -Force -Path $stage, "$stage\gen", "$stage\classes", "$stage\dex", (Split-Path $ks) | Out-Null
Copy-Item -LiteralPath (Join-Path $root 'app\src\main') -Destination "$stage\main" -Recurse

$src = "$stage\main"

Write-Host '[1/7] aapt2 compile 资源'
& "$bt\aapt2.exe" compile --dir "$src\res" -o "$stage\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile 失败' }

Write-Host '[2/7] aapt2 link 生成资源 APK 与 R.java'
& "$bt\aapt2.exe" link -I $plat --manifest "$src\AndroidManifest.xml" -o "$stage\app-unsigned.apk" `
    --java "$stage\gen" --min-sdk-version 24 --target-sdk-version 35 `
    --version-code 1 --version-name 1.0 --auto-add-overlay "$stage\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link 失败' }

Write-Host '[3/7] javac 编译 Java 源码'
$sources = @()
$sources += Get-ChildItem "$src\java" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sources += Get-ChildItem "$stage\gen" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$srcList = Join-Path $stage 'sources.txt'
[System.IO.File]::WriteAllLines($srcList, $sources, (New-Object System.Text.UTF8Encoding($false)))
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -bootclasspath $plat -d "$stage\classes" "@$srcList"
if ($LASTEXITCODE -ne 0) { throw 'javac 失败' }

Write-Host '[4/7] d8 转 dex'
$classes = Get-ChildItem "$stage\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
$classList = Join-Path $stage 'classes.txt'
[System.IO.File]::WriteAllLines($classList, $classes, (New-Object System.Text.UTF8Encoding($false)))
& "$bt\d8.bat" --release --lib $plat --min-api 24 --output "$stage\dex" "@$classList"
if ($LASTEXITCODE -ne 0) { throw 'd8 失败' }

Write-Host '[5/7] 把 classes.dex 打进 APK'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$stage\app-unsigned.apk", 'Update')
try {
    $zip.Entries | Where-Object { $_.FullName -eq 'classes.dex' } | ForEach-Object { $_.Delete() }
    [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$stage\dex\classes.dex", 'classes.dex', [System.IO.Compression.CompressionLevel]::Optimal)
} finally { $zip.Dispose() }

Write-Host '[6/7] zipalign 对齐'
& "$bt\zipalign.exe" -f -p 4 "$stage\app-unsigned.apk" "$stage\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign 失败' }

Write-Host '[7/7] 签名'
if (-not (Test-Path $ks)) {
    & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $ks -storetype PKCS12 -alias $ksAlias `
        -keyalg RSA -keysize 2048 -validity 10950 `
        -storepass $ksPass -keypass $ksPass `
        -dname 'CN=SMS Backup, OU=Local, O=Local, L=Kunming, ST=Yunnan, C=CN' 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'keytool 生成密钥失败' }
}
$apkStage = "$stage\smsbackup_v1.0.apk"
& "$bt\apksigner.bat" sign --ks $ks --ks-key-alias $ksAlias --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" `
    --v1-signing-enabled true --v2-signing-enabled true --out $apkStage "$stage\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner 签名失败' }
Copy-Item -LiteralPath $ks -Destination (Join-Path $root 'release.jks') -Force
$apk = Join-Path $root '短信备份_v1.0.apk'
Copy-Item -LiteralPath $apkStage -Destination $apk -Force
& "$bt\apksigner.bat" verify --print-certs $apk | Select-Object -First 4
& "$bt\aapt2.exe" dump badging $apk | Select-String -Pattern 'package:|sdkVersion|targetSdkVersion|application-label:|uses-permission' | ForEach-Object { $_.Line }
Write-Host "完成：$apk"
Get-Item -LiteralPath $apk | Select-Object Name, Length, LastWriteTime