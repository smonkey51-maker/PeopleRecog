P=it.nforcolin.peoplerecog
apri(){ # nome, secondi
 adb logcat -b all -c; adb shell input keyevent KEYCODE_HOME; sleep 2
 adb shell am start -W -n $P/.ui.MainActivity | grep -E 'Status|LaunchState|Activity:|Warning'
 sleep 12; adb exec-out screencap -p > foto/$1-a.png
 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | tr '\n' ' '; echo
 adb shell input keyevent KEYCODE_BACK; sleep 2; adb shell am start -n $P/.ui.MainActivity >/dev/null; sleep $2
 adb exec-out screencap -p > foto/$1-b.png
 echo "ESITO $1 pid=$(adb shell pidof $P)"; adb logcat -d -b crash | tail -45
 adb logcat -d | grep -E 'Force finishing|has died|FATAL|lowmemory|Fatal signal' | head -5
}
mkdir -p foto
for b in 28 30; do adb uninstall $P >/dev/null 2>&1; adb install -g $b.apk; apri pulita-$b 60; done
adb uninstall $P >/dev/null; adb install -g 28.apk; apri prima-28 15; adb shell am force-stop $P; adb install -r -g 30.apk; apri aggiornata-30 45
