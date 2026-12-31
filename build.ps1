$ErrorActionPreference = "Stop"
$dir = "C:\Users\Jokubas\.gemini\antigravity\scratch\G10IrProgrammer"
$jbr = "C:\Program Files\Android\Android Studio\jbr\bin"
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$bt  = "$sdk\build-tools\36.0.0"
$jar = "$sdk\platforms\android-36\android.jar"

$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:PATH = "$jbr;$env:PATH"

New-Item -ItemType Directory -Force -Path "$dir\build\res", "$dir\build\gen", "$dir\build\classes", "$dir\build\dex" | Out-Null

Write-Output "1. Compiling resources with aapt2..."
& "$bt\aapt2.exe" compile --dir "$dir\res" -o "$dir\build\res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Output "2. Linking resources & generating R.java..."
& "$bt\aapt2.exe" link -o "$dir\build\unsigned.apk" `
    --manifest "$dir\AndroidManifest.xml" `
    -I $jar `
    --java "$dir\build\gen" `
    "$dir\build\res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Output "3. Compiling Java sources..."
$javaFiles = @(
    "$dir\build\gen\com\dopinder\g10ir\R.java",
    "$dir\src\com\dopinder\g10ir\IrEncoder.java",
    "$dir\src\com\dopinder\g10ir\EdidDetector.java",
    "$dir\src\com\dopinder\g10ir\TvPresets.java",
    "$dir\src\com\dopinder\g10ir\IrdbClient.java",
    "$dir\src\com\dopinder\g10ir\G10BleFlasher.java",
    "$dir\src\com\dopinder\g10ir\MainActivity.java"
)
& "$jbr\javac.exe" --release 11 -cp $jar -d "$dir\build\classes" @javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Output "4. Dexing with d8..."
$classFiles = Get-ChildItem -Path "$dir\build\classes" -Recurse -Filter "*.class" | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --min-api 31 --lib $jar --output "$dir\build\dex" @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Output "5. Packaging classes.dex into APK..."
Push-Location "$dir\build\dex"
& "$jbr\jar.exe" uf "$dir\build\unsigned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "jar uf failed" }

Write-Output "6. Zipaligning..."
& "$bt\zipalign.exe" -f 4 "$dir\build\unsigned.apk" "$dir\build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Output "7. Signing APK..."
$ks = "$dir\build\release-debug.jks"
if (-not (Test-Path $ks)) {
    & "$jbr\keytool.exe" -genkeypair -v -keystore $ks -storepass android -alias g10ir -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=G10IR,O=Dopinder,C=US"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android --out "$dir\G10IrProgrammer.apk" "$dir\build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

$size = (Get-Item "$dir\G10IrProgrammer.apk").Length
Write-Output "SUCCESS: $dir\G10IrProgrammer.apk ($size bytes)"
