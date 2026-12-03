-dontobfuscate
-dontoptimize
-keepattributes *
-keep class app.revanced.** {
  *;
}
-keep class com.risound.extension.** {
  *;
}
-keep class com.google.** {
  *;
}
# Kotlin function interfaces implemented by extensions are called by the app, not by the extension itself.
# Keep their methods, otherwise R8 strips "invoke" from the extension implementations.
-keep interface kotlin.jvm.functions.** {
  *;
}
# NewPipeExtractor and its libraries (moved into app.risound.shaded) load parts of themselves by reflection.
-keep class app.risound.shaded.** {
  *;
}
-dontwarn app.risound.shaded.**
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**

