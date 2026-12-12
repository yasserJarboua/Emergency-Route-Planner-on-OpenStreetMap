#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-1.0.0}"

rm -rf target/app target/installer
mvn -B -DskipTests package dependency:copy-dependencies \
  -DincludeScope=runtime -DoutputDirectory=target/app
cp target/emergency-route-planner-*.jar target/app/emergency-route-planner.jar

jpackage \
  --type dmg \
  --name "Emergency Route Planner" \
  --app-version "$VERSION" \
  --vendor "ERP Team" \
  --input target/app \
  --main-jar emergency-route-planner.jar \
  --main-class com.erp.Launcher \
  --dest target/installer

ls -l target/installer
