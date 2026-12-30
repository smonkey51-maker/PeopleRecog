# Il codice è pubblico: si toglie quello che non serve, i nomi restano leggibili negli errori.
-dontobfuscate
# ONNX Runtime chiama queste classi dal codice nativo.
-keep class ai.onnxruntime.** { *; }
