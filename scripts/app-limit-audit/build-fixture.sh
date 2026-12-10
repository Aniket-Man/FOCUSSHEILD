#!/usr/bin/env bash
set -euo pipefail
dir="$1"
mkdir -p "$dir"/{class,dex,res}
bt=$(find "$ANDROID_HOME/build-tools" -name aapt -type f | sort -V | tail -1)
bt=$(dirname "$bt")
jar="$ANDROID_HOME/platforms/android-35/android.jar"
cat > "$dir/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="net.focusfixture.timer" android:versionCode="1" android:versionName="fixture">
 <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35"/>
 <application android:label="App Limit Fixture">
   <activity android:name=".FixtureActivity" android:exported="true"/>
 </application>
</manifest>
XML
"$bt/aapt" package -f -M "$dir/AndroidManifest.xml" -I "$jar" -S "$dir/res" -F "$dir/raw.apk"
javac --release 8 -cp "$jar" -d "$dir/class" scripts/app-limit-audit/FixtureActivity.java
"$bt/d8" --lib "$jar" --output "$dir/dex" "$dir/class/net/focusfixture/timer/FixtureActivity.class"
(cd "$dir/dex" && zip -q "$dir/raw.apk" classes.dex)
"$bt/zipalign" -f 4 "$dir/raw.apk" "$dir/aligned.apk"
keytool -genkeypair -alias fixture -keyalg RSA -keystore "$dir/test.jks" -storepass fixturepass -keypass fixturepass -dname CN=DisposableAppLimitFixture >/dev/null 2>&1
"$bt/apksigner" sign --ks "$dir/test.jks" --ks-pass pass:fixturepass --out "$dir/fixture.apk" "$dir/aligned.apk"
