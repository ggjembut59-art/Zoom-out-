#!/usr/bin/env bash
# Zoom Window: jendela pembesar melayang.
set -e
DIR=android/app/src/main/java/com/demo/zoomwin
RES=android/app/src/main/res
mkdir -p "$DIR" "$RES/drawable" "$RES/mipmap-anydpi-v26"

cp tools/java/*.java "$DIR/"

cat > "$RES/drawable/ic_logo_bg.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="54"
                android:startY="0"
                android:endX="54"
                android:endY="108"
                android:startColor="#1F2536"
                android:endColor="#090B10"
                android:type="linear" />
        </aapt:attr>
    </path>
</vector>
XML

cat > "$RES/drawable/ic_logo_fg.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#00000000"
        android:pathData="M50,50m-16,0a16,16 0 1,0 32,0a16,16 0 1,0 -32,0"
        android:strokeWidth="5"
        android:strokeLineCap="round">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="34"
                android:startY="34"
                android:endX="78"
                android:endY="78"
                android:startColor="#FFB020"
                android:endColor="#FF7A1A"
                android:type="linear" />
        </aapt:attr>
    </path>
    <path
        android:fillColor="#00000000"
        android:pathData="M62,62L75,75M44,50L56,50M50,44L50,56"
        android:strokeWidth="5"
        android:strokeLineCap="round">
        <aapt:attr name="android:strokeColor">
            <gradient
                android:startX="34"
                android:startY="34"
                android:endX="78"
                android:endY="78"
                android:startColor="#FFB020"
                android:endColor="#FF7A1A"
                android:type="linear" />
        </aapt:attr>
    </path>
</vector>
XML

for n in ic_launcher ic_launcher_round; do
cat > "$RES/mipmap-anydpi-v26/$n.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_logo_bg" />
    <foreground android:drawable="@drawable/ic_logo_fg" />
</adaptive-icon>
XML
done

python3 - <<'PY'
import re
p = 'android/app/src/main/AndroidManifest.xml'
s = open(p, encoding='utf-8').read()
if 'ZoomService' not in s:
    perms = ('<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />\n'
             '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n'
             '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />\n'
             '    <application')
    svc = ('    <service android:name=".ZoomService" android:exported="false" '
           'android:foregroundServiceType="mediaProjection" />\n'
           '    </application>')
    s = s.replace('<application', perms, 1)
    s = s.replace('</application>', svc, 1)
s = s.replace('@style/AppTheme.NoActionBarLaunch', '@android:style/Theme.DeviceDefault.NoActionBar')
open(p, 'w', encoding='utf-8').write(s)

q = 'android/app/src/main/res/values/strings.xml'
t = open(q, encoding='utf-8').read()
t = re.sub(r'(<string name="app_name">).*?(</string>)', r'\1Zoom Window\2', t)
t = re.sub(r'(<string name="title_activity_main">).*?(</string>)', r'\1Zoom Window\2', t)
open(q, 'w', encoding='utf-8').write(t)
print('Zoom Window dipatch')
PY
