# Foto della schermata dell'APK pubblicato: serve a guardarla, non blocca le prove.
mkdir -p foto
adb install -r -g app/build/outputs/apk/release/*.apk
adb shell am start -W -n it.nforcolin.peoplerecog/.ui.MainActivity
for i in 1 2 3; do sleep 20; adb exec-out screencap -p > foto/schermata-$i.png; done
