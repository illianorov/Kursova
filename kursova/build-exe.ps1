#Requires -Version 5.1
# Build script: currency-calculator -> standalone Windows app-image (no JRE needed)
# Uses JDK 26 jpackage + IntelliJ bundled Maven

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# --- Paths ---
$JAVA_HOME_PATH = "C:\Users\evstafij\.jdks\openjdk-26.0.1"
$MVN            = "C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3\bin\mvn.cmd"
$JPACKAGE       = "$JAVA_HOME_PATH\bin\jpackage.exe"
$JDEPS          = "$JAVA_HOME_PATH\bin\jdeps.exe"
$PROJECT_DIR    = $PSScriptRoot
$TARGET         = "$PROJECT_DIR\target"
$DEPS_DIR       = "$TARGET\dependencies"
$OUT_DIR        = "$TARGET\exe-output"
$APP_NAME       = "CurrencyCalculator"
$APP_VERSION    = "1.0.0"
$MAIN_JAR       = "currency-calculator-$APP_VERSION.jar"
$MAIN_CLASS     = "ua.karazin.cb22.calc.Main"

# --- Check tools ---
foreach ($tool in @($JPACKAGE, $JDEPS, $MVN)) {
    if (-not (Test-Path $tool)) {
        Write-Error "Not found: $tool"
        exit 1
    }
}

$env:JAVA_HOME = $JAVA_HOME_PATH
$env:PATH      = "$JAVA_HOME_PATH\bin;$env:PATH"

# --- Step 1: build ---
Write-Host ""
Write-Host "=== Step 1: mvn clean package ===" -ForegroundColor Cyan
& $MVN -f "$PROJECT_DIR\pom.xml" clean package -DskipTests
if ($LASTEXITCODE -ne 0) { Write-Error "Maven build failed"; exit 1 }

# --- Step 2: copy runtime deps ---
Write-Host ""
Write-Host "=== Step 2: copy runtime dependencies ===" -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $DEPS_DIR | Out-Null
& $MVN -f "$PROJECT_DIR\pom.xml" dependency:copy-dependencies `
    "-DoutputDirectory=$DEPS_DIR" `
    -DincludeScope=runtime
if ($LASTEXITCODE -ne 0) { Write-Error "dependency:copy-dependencies failed"; exit 1 }

# main jar must also be in --input directory
Copy-Item "$TARGET\$MAIN_JAR" "$DEPS_DIR\" -Force

Write-Host "JARs in dependencies:" -ForegroundColor Gray
Get-ChildItem $DEPS_DIR -Filter "*.jar" | ForEach-Object {
    Write-Host ("  {0,-50} {1,6} KB" -f $_.Name, [math]::Round($_.Length/1KB))
}

# --- Step 3: jdeps (informational) ---
Write-Host ""
Write-Host "=== Step 3: jdeps --print-module-deps ===" -ForegroundColor Cyan
$cpJars = (Get-ChildItem $DEPS_DIR -Filter "*.jar" |
           Where-Object { $_.Name -ne $MAIN_JAR } |
           Select-Object -ExpandProperty FullName) -join ";"
$detectedModules = & $JDEPS --ignore-missing-deps --print-module-deps `
    --multi-release 21 `
    --class-path $cpJars `
    "$DEPS_DIR\$MAIN_JAR" 2>&1
Write-Host "jdeps detected: $detectedModules" -ForegroundColor Yellow

# --- Step 4: jpackage app-image ---
Write-Host ""
Write-Host "=== Step 4: jpackage --type app-image ===" -ForegroundColor Cyan

if (Test-Path "$OUT_DIR\$APP_NAME") {
    Remove-Item "$OUT_DIR\$APP_NAME" -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $OUT_DIR | Out-Null

# Modules: Swing/FlatLaf + HTTP client (NBU API) + logging + HTTPS/TLS + locale data
$MODULES = "java.desktop,java.net.http,java.logging,java.sql,jdk.crypto.ec,jdk.localedata"

$iconArgs = @()
if (Test-Path "$PROJECT_DIR\icon.ico") {
    $iconArgs = @("--icon", "$PROJECT_DIR\icon.ico")
    Write-Host "  Using icon: $PROJECT_DIR\icon.ico" -ForegroundColor Gray
} else {
    Write-Host "  No icon.ico found, skipping --icon" -ForegroundColor Gray
}

$jpackageArgs = @(
    "--type",         "app-image",
    "--input",        $DEPS_DIR,
    "--main-jar",     $MAIN_JAR,
    "--main-class",   $MAIN_CLASS,
    "--name",         $APP_NAME,
    "--app-version",  $APP_VERSION,
    "--dest",         $OUT_DIR,
    "--java-options", "-Dfile.encoding=UTF-8",
    "--java-options", "-Duser.language=uk -Duser.country=UA",
    "--java-options", "--add-opens=java.base/java.lang=ALL-UNNAMED",
    "--java-options", "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
    "--add-modules",  $MODULES,
    "--jlink-options","--strip-debug --no-header-files --no-man-pages --compress=zip-6"
) + $iconArgs

Write-Host "  Running jpackage..." -ForegroundColor Gray
& $JPACKAGE @jpackageArgs
if ($LASTEXITCODE -ne 0) { Write-Error "jpackage failed (exit $LASTEXITCODE)"; exit 1 }

# --- Step 5: create ZIP ---
Write-Host ""
Write-Host "=== Step 5: create ZIP ===" -ForegroundColor Cyan
$zipPath = "$TARGET\$APP_NAME.zip"
if (Test-Path $zipPath) { Remove-Item $zipPath -Force }
Compress-Archive -Path "$OUT_DIR\$APP_NAME" -DestinationPath $zipPath
$zipSize  = [math]::Round((Get-Item $zipPath).Length / 1MB, 1)
$appSize  = [math]::Round((Get-ChildItem "$OUT_DIR\$APP_NAME" -Recurse |
                           Measure-Object Length -Sum).Sum / 1MB, 1)
$exePath  = "$OUT_DIR\$APP_NAME\$APP_NAME.exe"

Write-Host ""
Write-Host "=== BUILD COMPLETE ===" -ForegroundColor Green
Write-Host "  EXE  : $exePath" -ForegroundColor Green
Write-Host "  ZIP  : $zipPath" -ForegroundColor Green
Write-Host "  Size : $appSize MB (folder)  /  $zipSize MB (zip)" -ForegroundColor Green
Write-Host ""
Write-Host "  How to use (no Java needed):" -ForegroundColor Cyan
Write-Host "    1. Copy $APP_NAME.zip to USB drive" -ForegroundColor Cyan
Write-Host "    2. Extract to any folder" -ForegroundColor Cyan
Write-Host "    3. Double-click $APP_NAME.exe" -ForegroundColor Cyan
