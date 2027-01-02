# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# disable obfuscation
-dontobfuscate

# Keep JNI interface
-keep class com.carlson.lyraime.core.* { *; }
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

# Suppress type-check warnings for eclpse TM4E
-dontwarn org.eclipse.tm4e.**
-dontwarn io.github.rosemoe.sora.langs.textmate.**

# Git support (JGit, JSch)
# JGit: only reflection / ServiceLoader entry points need to be kept.
-keep class org.eclipse.jgit.transport.ssh.jsch.JschSessionFactory { <init>(); }
# JGit translation bundles are created reflectively and populated via reflection.
-keep class * extends org.eclipse.jgit.nls.TranslationBundle {
    public <init>();
    public java.lang.String *;
}
-keep class * implements org.eclipse.jgit.lib.SignerFactory { <init>(); }
-keep class * implements org.eclipse.jgit.lib.SignatureVerifierFactory { <init>(); }
-keep class * extends org.eclipse.jgit.transport.SshSessionFactory { <init>(); }

# JSch loads algorithm classes by name via Class.forName.
-keep class com.jcraft.jsch.** {
    <init>();
    public *;
}

-dontwarn org.eclipse.jgit.**
-dontwarn com.jcraft.jsch.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
-dontwarn org.ietf.jgss.**
-dontwarn org.bouncycastle.**