# ExambroDX app-specific R8 rules.
# Keep this file intentionally minimal. Flutter and AndroidX ship their own consumer rules.

# Preserve JNI method/class names used by the C++ policy bridge.
-keep class org.exambrodx.security.NativeExamUrlPolicy { *; }
