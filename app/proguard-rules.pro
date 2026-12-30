# Il codice è pubblico: si toglie quello che non serve, i nomi restano leggibili negli errori.
-dontobfuscate
# ONNX Runtime chiama queste classi dal codice nativo.
-keep class ai.onnxruntime.** { *; }
# Classi create per riflessione: le regole delle librerie (ML Kit, AndroidX) tengono la classe ma non il costruttore,
# che R8 toglierebbe.
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keepclassmembers @com.google.android.gms.common.util.DynamiteApi class * { <init>(...); }
-keepclassmembers @androidx.annotation.Keep class * { <init>(...); }
# ML Kit e MediaPipe leggono classi e campi anche dal codice nativo, senza regole complete: restano interi.
-keep class com.google.mlkit.** { *; }
-keep class com.google.mediapipe.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.libraries.** { *; }
-keep class com.google.android.odml.** { *; }
