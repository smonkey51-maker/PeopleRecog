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
adb install -g 30.apk; apri pulita-30 20
adb install -r -g 31.apk; apri sopra-31 60
adb uninstall $P >/dev/null; adb install -g 31.apk; apri pulita-31 40
