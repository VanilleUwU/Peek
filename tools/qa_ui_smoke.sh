#!/usr/bin/env bash
# Disposable runner only. Neither fixture activity nor its local transport is in release sources.
set -euo pipefail
export ANDROID_HOME="${ANDROID_HOME:?Android SDK is required}"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
mkdir -p app/src/debug/java/com/vanilletee/peek/fixture app/src/debug/res/xml
cat >app/src/debug/AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:networkSecurityConfig="@xml/qa_loopback">
<activity android:name=".fixture.ShareSender" android:exported="true"/>
<activity android:name=".fixture.FixturePlayer" android:exported="true" android:supportsPictureInPicture="true" android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation" android:theme="@style/Theme.Peek.Overlay"/>
</application></manifest>
XML
cat >app/src/debug/res/xml/qa_loopback.xml <<'XML'
<network-security-config><base-config cleartextTrafficPermitted="false"/>
<domain-config cleartextTrafficPermitted="true"><domain>127.0.0.1</domain></domain-config>
</network-security-config>
XML
cat >app/src/debug/java/com/vanilletee/peek/fixture/Fixtures.kt <<'KT'
package com.vanilletee.peek.fixture
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vanilletee.peek.domain.VideoExtractor
import com.vanilletee.peek.ui.PeekViewModel
import com.vanilletee.peek.ui.screens.PeekScreen
import com.vanilletee.peek.ui.theme.PeekTheme

class ShareSender : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Synthetic example https://example.invalid/peek-fixture"), "Share test link"))
        }
    }
}

class FixturePlayer : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val model = PeekViewModel(object : VideoExtractor {
            override suspend fun extract(url: String): VideoExtractor.ExtractionResult =
                VideoExtractor.ExtractionResult.Success(VideoExtractor.VideoResult("http://127.0.0.1:8765/fixture.mp4", "synthetic"))
        })
        setContent { PeekTheme { PeekScreen("fixture", { finish() }, { error(it) }, model) } }
    }
}
KT
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.vanilletee.peek.test/androidx.test.runner.AndroidJUnitRunner | tee /tmp/peek-instrument.log
grep -Eq '^OK \([1-9][0-9]* tests?\)' /tmp/peek-instrument.log
# Test URLs rendered by the native chooser must not contact a content provider.
adb shell svc wifi disable
adb shell svc data disable
adb logcat -c
adb shell am start -W -n com.vanilletee.peek/.fixture.ShareSender
python3 tools/qa_tap_node.py Peek
sleep 1
adb logcat -d -b events > /tmp/peek-activity-events.log
grep -E 'wm_(create|resume)_activity.*com.vanilletee.peek/.PeekActivity' /tmp/peek-activity-events.log
echo 'PASS system chooser offered Peek and selecting it launched the real PeekActivity (unsupported .invalid link intentionally rejected).'
mkdir -p /tmp/peek-fixture
ffmpeg -hide_banner -loglevel error -f lavfi -i testsrc2=size=128x192:rate=15 -t 10 -an -c:v libx264 -pix_fmt yuv420p -movflags +faststart -y /tmp/peek-fixture/fixture.mp4
python3 -m http.server 8765 --bind 127.0.0.1 --directory /tmp/peek-fixture >/tmp/peek-http.log 2>&1 &
server=$!
trap 'kill "$server" 2>/dev/null || true' EXIT
adb reverse tcp:8765 tcp:8765
adb logcat -c
adb shell am start -W -n com.vanilletee.peek/.fixture.FixturePlayer
for i in {1..25}; do
  adb logcat -d -s VideoPlayer:D > /tmp/peek-player.log
  if grep -Fq 'First frame rendered' /tmp/peek-player.log && grep -Fq 'Has video track: true' /tmp/peek-player.log; then break; fi
  sleep 1
done
cat /tmp/peek-player.log
grep -Fq 'First frame rendered' /tmp/peek-player.log
grep -Fq 'Has video track: true' /tmp/peek-player.log
echo 'PASS production player rendered synthetic silent video using an isolated local resolver.'
python3 tools/qa_tap_node.py Menu
python3 tools/qa_tap_node.py PiP
for i in {1..12}; do
  adb shell dumpsys activity activities >/tmp/peek-tasks.txt
  if grep -Ei 'Task\{.*(A=|affinity=).*com\.vanilletee\.peek.*mode=pinned' /tmp/peek-tasks.txt; then
    echo 'PASS system reports Peek fixture task in pinned mode after real player PiP action.'
    exit 0
  fi
  sleep 1
done
grep -Ei 'Task\{|pinned|FixturePlayer' /tmp/peek-tasks.txt | head -80
exit 1
