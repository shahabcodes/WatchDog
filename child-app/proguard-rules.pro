# Default optimized rules apply via proguard-android-optimize.txt.
# Add keep rules here as the enforcement/location services are added.

# ONNX Runtime (the "Check pictures" model) is called from native code by name.
-keep class ai.onnxruntime.** { *; }
