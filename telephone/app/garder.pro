-keep class ai.onnxruntime.** { *; }
# ML Kit looks these classes up by name.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
