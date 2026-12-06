# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# disable obfuscation
-dontobfuscate

# Keep JNI interface
-keep class com.osfans.trime.core.* { *; }
-keep class com.k2fsa.sherpa.onnx.* { *; }

# remove kotlin null checks
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    static void checkNotNull(...);
    static void checkExpressionValueIsNotNull(...);
    static void checkNotNullExpressionValue(...);
    static void checkReturnedValueIsNotNull(...);
    static void checkFieldIsNotNull(...);
    static void checkParameterIsNotNull(...);
    static void checkNotNullParameter(...);
}

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Suppress R8 warnings for joni (Oniguruma regex engine used by TextMate)
-dontwarn org.joni.**
-keep class org.joni.** { *; }

# Suppress type-check warnings for eclpse TM4E
-dontwarn org.eclipse.tm4e.**
-keep class org.eclipse.tm4e.** { *; }

-dontwarn io.github.rosemoe.sora.langs.textmate.**
-keep class io.github.rosemoe.sora.langs.textmate.** { *; }

# Git support (JGit, JSch, BouncyCastle)
-keep class org.eclipse.jgit.** { *; }
-keep class com.jcraft.jsch.** { *; }
-keep class org.bouncycastle.crypto.** { *; }
-keep class org.bouncycastle.math.** { *; }
-keep class org.bouncycastle.bcpg.** { *; }
-keep class org.bouncycastle.openpgp.** { *; }
-dontwarn org.eclipse.jgit.**
-dontwarn com.jcraft.jsch.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
-dontwarn org.ietf.jgss.**
-dontwarn org.bouncycastle.**
