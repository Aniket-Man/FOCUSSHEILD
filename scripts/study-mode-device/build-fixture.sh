#!/usr/bin/env bash
set -eo pipefail
dir="${1:?target work directory}"
mkdir -p "$dir"/{class,dex,res/values,src}
bt=$(find "$ANDROID_HOME/build-tools" -name aapt -type f | sort -V | tail -1)
bt=${bt%/aapt}
jar="$ANDROID_HOME/platforms/android-35/android.jar"
cat > "$dir/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.google.android.youtube" android:versionCode="1" android:versionName="fixture">
 <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35"/>
 <application android:label="YouTube Study Mode test fixture">
   <activity android:name=".ScenarioActivity" android:exported="true" android:launchMode="singleTop"/>
 </application>
</manifest>
XML
{ echo '<resources>'; for id in home_feed reel_player_view headline_title watch_panel watch_player watch_title_text channel_name subscribe_button; do printf '<item type="id" name="%s" />\n' "$id"; done; echo '</resources>'; } > "$dir/res/values/ids.xml"
"$bt/aapt" package -f -M "$dir/AndroidManifest.xml" -I "$jar" -S "$dir/res" -F "$dir/raw.apk"
javac --release 8 -cp "$jar" -d "$dir/class" scripts/study-mode-device/ScenarioActivity.java
"$bt/d8" --lib "$jar" --output "$dir/dex" "$dir/class/com/google/android/youtube/ScenarioActivity.class"
(cd "$dir/dex" && zip -q "$dir/raw.apk" classes.dex)
"$bt/zipalign" -f 4 "$dir/raw.apk" "$dir/aligned.apk"
keytool -genkeypair -alias fixture -keyalg RSA -keystore "$dir/test.jks" -storepass fixturepass -keypass fixturepass -dname CN=DisposableEmulatorFixture >/dev/null 2>&1
"$bt/apksigner" sign --ks "$dir/test.jks" --ks-pass pass:fixturepass --out "$dir/fixture.apk" "$dir/aligned.apk"
