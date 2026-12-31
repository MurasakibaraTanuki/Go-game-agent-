#!/usr/bin/env bash
# Fast CI gate; no KataGo binary or model download needed.
set -euo pipefail
cd "$(dirname "$0")/../.."
src=android/src/org/gomasters/mobile
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/tests" "$work/classes"
javac -encoding UTF-8 --release 8 -d "$work/tests" \
  "$src/SchoolStory.java" "$src/RivalTalk.java" "$src/YukiTalk.java" "$src/PixelFlow.java" "$src/Season.java" "$src/SchoolDay.java" "$src/GameRecord.java" "$src/GameRules.java" "$src/Counting.java" "$src/ReviewTree.java" "$src/CoachText.java" "$src/BoardInsights.java" \
  "$src/GameTiming.java" "$src/PuzzleLibrary.java" "$src/PuzzleCatalog.java" "$src/PlayerRating.java" "$src/GoEngine.java" "$src/Json.java" "$src/Novel.java" "$src/NovelClub.java" "$src/MatchClock.java" "$src/StoryGame.java" \
  android/tests/{Counting,YukiTalk,RivalTalk,PixelFlow,SchoolDay,SchoolStory,GameRecord,ReviewTree,CoachText,BoardInsights,GameTiming,PuzzleLibrary,PlayerRating,GoEngine,Novel,NovelPlay,StoryGame}Test.java
for test in CountingTest YukiTalkTest RivalTalkTest PixelFlowTest SchoolDayTest SchoolStoryTest GameRecordTest ReviewTreeTest CoachTextTest BoardInsightsTest GameTimingTest PuzzleLibraryTest PlayerRatingTest GoEngineTest NovelTest NovelPlayTest StoryGameTest; do
  java -cp "$work/tests" "org.gomasters.mobile.$test"
done
python3 -m py_compile android/models.py android/prepare_studio.py android/verify_apk.py android/tools/build_novel.py android/tests/device.py
bash -n android/build.sh android/native-x86.sh
sdk=${ANDROID_HOME:?Set ANDROID_HOME}
platform="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$platform" ]]; then
  "$sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35"
fi
javac -encoding UTF-8 --release 8 -cp "$platform" -d "$work/classes" "$src/"*.java
echo "Android Java sources compile successfully"

javac -encoding UTF-8 --release 8 -cp "$work/classes:$platform" -d "$work/tests" android/tests/ReviewSummaryTest.java
java -cp "$work/classes:$work/tests" org.gomasters.mobile.ReviewSummaryTest
