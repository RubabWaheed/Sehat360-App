#!/bin/bash
# Builds a step-by-step git history (100+ commits) from the files in this folder.
# Commit dates are the real time you run it (nothing is back-dated).
# Run from the project folder in Git Bash:   bash make_history.sh
# Needs git config user.name and user.email already set.
set -e
[ -d .git ] && { echo "A .git folder already exists. Delete it first (PowerShell: Remove-Item -Recurse -Force .git)"; exit 1; }
git init -q
git branch -M main
git config core.autocrlf false 2>/dev/null || true

# 1) every file git would add (respects .gitignore), in a logical order
git ls-files -co --exclude-standard | grep -v '^make_history.sh$' > /tmp/all_files.$$
order(){ # priority prefix, then name
  while read -r f; do
    case "$f" in
      .gitignore|LICENSE|settings.gradle|build.gradle|gradle.properties|gradlew*|gradle/*) p=1;;
      app/build.gradle|app/proguard-rules.pro|app/google-services.json.example) p=2;;
      app/src/main/AndroidManifest.xml) p=3;;
      app/src/main/res/values*) p=4;;
      app/src/main/res/*) p=5;;
      app/src/main/java/*/data/*) p=6;;
      app/src/main/java/*/ml/*) p=7;;
      app/src/main/java/*/ui/auth/*|app/src/main/java/*/ui/profile/*) p=8;;
      app/src/main/java/*/ui/scan/*|app/src/main/java/*/ui/common/*) p=9;;
      app/src/main/java/*/ui/history/*|app/src/main/java/*/ui/home/*) p=10;;
      app/src/main/java/*/ui/ai/*|app/src/main/assets/*) p=11;;
      app/src/main/java/*/ui/care/*|app/src/main/java/*/ui/tools/*) p=12;;
      app/src/main/java/*/reminder/*) p=13;;
      app/src/main/java/*/sync/*|app/src/main/java/*/ui/admin/*|firebase/*) p=14;;
      app/src/main/java/*) p=15;;
      app/src/test/*) p=16;;
      ml_training/*) p=17;;
      docs/trained_models/*) p=18;;
      docs/images/*|docs/screenshots/*) p=19;;
      README.md|REQUIREMENTS.md|REPORT.md|REPORT.txt|docs/*) p=20;;
      *) p=15;;
    esac
    echo "$p $f"
  done < /tmp/all_files.$$ | sort -s -k1,1n -k2 | cut -d' ' -f2-
}
order > /tmp/ordered.$$
TOTAL=$(wc -l < /tmp/ordered.$$)
N=105
SIZE=$(( TOTAL / N )); [ "$SIZE" -lt 1 ] && SIZE=1
echo "Files: $TOTAL, files per commit: $SIZE"

msg(){ # readable message from the first file of the chunk
  f="$1"
  case "$f" in
    .gitignore|LICENSE|settings.gradle|build.gradle|gradle.properties|gradlew*|gradle/*) echo "Set up Gradle project and build files";;
    app/build.gradle|app/proguard-rules.pro|app/google-services.json.example) echo "Configure app module and Firebase placeholder";;
    app/src/main/AndroidManifest.xml) echo "Add manifest, permissions and receivers";;
    app/src/main/res/values*) echo "Add strings, colours and themes";;
    app/src/main/res/layout*) echo "Add screen layouts";;
    app/src/main/res/drawable*) echo "Add drawables and icons";;
    app/src/main/res/*) echo "Add app resources";;
    app/src/main/java/*/data/*) echo "Add Room database, DAOs and models";;
    app/src/main/java/*/ml/*) echo "Add analysis logic (signal processing, assistant, food, quizzes)";;
    app/src/main/java/*/ui/auth/*|app/src/main/java/*/ui/profile/*) echo "Add login, sign up and profile screens";;
    app/src/main/java/*/ui/scan/*|app/src/main/java/*/ui/common/*) echo "Add scan screens and shared UI";;
    app/src/main/java/*/ui/history/*|app/src/main/java/*/ui/home/*) echo "Add home and history screens";;
    app/src/main/java/*/ui/ai/*|app/src/main/assets/*) echo "Add offline health assistant and knowledge base";;
    app/src/main/java/*/ui/care/*|app/src/main/java/*/ui/tools/*) echo "Add wellness tools, food diary and quick tests";;
    app/src/main/java/*/reminder/*) echo "Add medicine alarms and reminders";;
    app/src/main/java/*/sync/*|app/src/main/java/*/ui/admin/*|firebase/*) echo "Add cloud sync, admin portal and Firestore rules";;
    app/src/main/java/*) echo "Add app classes";;
    app/src/test/*) echo "Add unit tests";;
    ml_training/*) echo "Add model training and evaluation scripts";;
    docs/trained_models/*) echo "Add trained model reports";;
    docs/images/*|docs/screenshots/*) echo "Add banner and screenshots";;
    README.md) echo "Add README";;
    REQUIREMENTS.md) echo "Add REQUIREMENTS";;
    REPORT.md|REPORT.txt) echo "Add project report";;
    docs/*) echo "Add documentation";;
    *) echo "Add project files";;
  esac
}

i=0; k=0
while true; do
  chunk=$(sed -n "$((i*SIZE+1)),$(( (i+1)*SIZE ))p" /tmp/ordered.$$)
  [ -z "$chunk" ] && break
  i=$((i+1))
  echo "$chunk" | while IFS= read -r f; do git add -- "$f"; done
  first=$(echo "$chunk" | head -1)
  git commit -q -m "$(msg "$first") (part $i)" || true
done
git add make_history.sh; git commit -q -m "Add history helper script"
rm -f /tmp/all_files.$$ /tmp/ordered.$$
echo "Commits: $(git rev-list --count HEAD)"
git log --oneline | head -5
