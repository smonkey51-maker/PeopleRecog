# Il codice è pubblico: si toglie quello che non serve, i nomi restano leggibili negli errori.
-dontobfuscate
# ONNX Runtime chiama queste classi dal codice nativo.
-keep class ai.onnxruntime.** { *; }
# Classi create per riflessione: le regole delle librerie (ML Kit, AndroidX) tengono la classe ma non il costruttore,
# che R8 toglierebbe.
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keepclassmembers @com.google.android.gms.common.util.DynamiteApi class * { <init>(...); }
-keepclassmembers @androidx.annotation.Keep class * { <init>(...); }
