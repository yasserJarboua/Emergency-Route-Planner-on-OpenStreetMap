#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="${1:-1.0.0}"
mvn -B -DskipTests package dependency:copy-dependencies \
    -DincludeScope=runtime -DoutputDirectory=target/libs
cp target/emergency-route-planner-*.jar target/libs/app.jar
jpackage --type deb --name EmergencyRoutePlanner --app-version "$VERSION" \
    --input target/libs --main-jar app.jar --main-class com.erp.Launcher \
    --dest target/installer --vendor "ERP team" --linux-shortcut
