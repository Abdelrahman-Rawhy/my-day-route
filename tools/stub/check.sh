#!/bin/bash
# javac check of the alarm/scanner Java files against tools/stub (sandbox has no Android SDK).
set -e
cd "$(dirname "$0")"
J=../../android/app/src/main/java/com/rawhy/mydayroute
rm -rf /tmp/stubout && mkdir -p /tmp/stubout
javac -nowarn -d /tmp/stubout $(find . -name '*.java') $J/AlarmKit.java $J/AlarmActivity.java $J/ScanActivity.java $J/AlarmBridge.java $J/CamView.java $J/PhotoMatch.java $J/PhotoActivity.java
echo "javac OK"
