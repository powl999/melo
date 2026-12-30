# Rules for the "shrunk" build only: a trial of a smaller APK. Release is not shrunk.
# What is kept here is reached by name, from a script, from native code or from a file, where the
# shrinker cannot see it. Every rule removed from here needs the app tried on a phone again.

# Names stay as they are, so crash reports read as they do today.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*

# Melo's own code: its native libraries, its add-ons and saved files name some of it.
-keep class in.melo.** { *; }
-keep class com.my.kizzy.** { *; }

# The script engines that open YouTube's streams find their own parts by name.
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-keep class com.dokar.quickjs.** { *; }

# Stream extraction: a script can call into the first two, and the time formats are looked up by name.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class com.metrolist.innertubex.** { *; }

# The page that proves this is a real player calls these from its script.
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }

# AutoMix's models: the native library builds these objects itself.
-keep class ai.onnxruntime.** { *; }

# Messages whose fields are found by name.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }

# The web client picks its engine and its formats from the lists in META-INF.
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keep class * implements io.ktor.serialization.kotlinx.KotlinxSerializationExtensionProvider { *; }

# Only on a computer, never on a phone.
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn javax.lang.model.**
-dontwarn jdk.dynalink.**
-dontwarn java.lang.management.**
-dontwarn com.google.re2j.**
-dontwarn org.slf4j.**
