param([string]$Version = "1.0.0")
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

Remove-Item -Recurse -Force target/app, target/installer -ErrorAction SilentlyContinue

mvn -B "-DskipTests" package dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/app"
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

Copy-Item (Get-ChildItem target/emergency-route-planner-*.jar | Select-Object -First 1).FullName target/app/emergency-route-planner.jar

jpackage `
  --type msi `
  --name "Emergency Route Planner" `
  --app-version $Version `
  --vendor "ERP Team" `
  --input target/app `
  --main-jar emergency-route-planner.jar `
  --main-class com.erp.Launcher `
  --dest target/installer `
  --win-shortcut `
  --win-menu
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

Get-ChildItem target/installer
