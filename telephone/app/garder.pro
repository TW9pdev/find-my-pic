-keep class ai.onnxruntime.** { *; }
# ML Kit retrouve ces classes par leur nom.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
