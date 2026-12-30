# Solo per le prove su emulatore: il codice dell'app e le librerie che l'APK delle prove usa in comune con l'app.
# ML Kit e ONNX restano ridotti come nella versione pubblicata, perché è quello che si vuole provare.
-keep class it.nforcolin.peoplerecog.** { *; }
-keep class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class androidx.tracing.** { *; }
-keep class androidx.concurrent.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class com.google.common.util.concurrent.** { *; }
