#!/bin/bash
# Creates a clean, step-by-step commit history for Sehat360-App.
# Run ONCE from the project folder (Git Bash on Windows, or any terminal):  bash make_commits.sh
# Requires: git config user.name / user.email already set to your GitHub details.
set -e
[ -d .git ] || git init -q
git branch -M main
c(){ msg="$1"; shift; git add -- "$@" 2>/dev/null || true; git diff --cached --quiet || git commit -q -m "$msg"; }
c "Add project skeleton and Gradle wrapper" .gitignore build.gradle settings.gradle gradle.properties gradle gradlew gradlew.bat LICENSE
c "Add app module build configuration" app/build.gradle app/proguard-rules.pro app/google-services.json.example
c "Add manifest and app resources" app/src/main/AndroidManifest.xml app/src/main/res
c "Add Room database and models" app/src/main/java/com/sehatscan360/app/data
c "Add authentication and profile screens" app/src/main/java/com/sehatscan360/app/ui/auth app/src/main/java/com/sehatscan360/app/ui/profile
c "Add heart rate, cough, voice and eyelid scans" app/src/main/java/com/sehatscan360/app/ui/scan app/src/main/java/com/sehatscan360/app/ml app/src/main/assets/models
c "Add history, trends and export" app/src/main/java/com/sehatscan360/app/ui/history
c "Add offline health assistant" app/src/main/java/com/sehatscan360/app/ui/ai app/src/main/assets
c "Add wellness, food diary and quick tools" app/src/main/java/com/sehatscan360/app/ui/care app/src/main/java/com/sehatscan360/app/ui/tools
c "Add medicine alarms and reminders" app/src/main/java/com/sehatscan360/app/reminder
c "Add cloud sync and admin portal" app/src/main/java/com/sehatscan360/app/sync app/src/main/java/com/sehatscan360/app/ui/admin firebase
c "Add shared UI helpers and language option" app/src/main/java/com/sehatscan360/app/ui/common
c "Add unit tests" app/src/test
c "Add remaining app sources" app
c "Add README, screenshots and banner" README.md docs/images docs/screenshots
c "Add REQUIREMENTS.md and upload guide" REQUIREMENTS.md docs/GITHUB_UPLOAD.md docs/CHANGELOG.md
c "Add commit helper script" make_commits.sh
git add -A; git diff --cached --quiet || git commit -q -m "Final touches"
git log --oneline | cat
