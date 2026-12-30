# libtorrent4j looks up SWIG classes, methods and callbacks by name from native code.
-keep class org.libtorrent4j.swig.** { *; }
-keep class org.libtorrent4j.** extends org.libtorrent4j.swig.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Media3, Compose and OkHttp also provide consumer rules. Retain optional reflection targets.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-keep class androidx.media3.exoplayer.ext.** { *; }
-keep class androidx.media3.** implements androidx.media3.exoplayer.source.MediaSource$Factory { public <init>(...); }
-keep class okhttp3.internal.platform.android.AndroidSocketAdapter { *; }
-keepclassmembers,allowoptimization class app.yanbo.** {
    @androidx.compose.runtime.Composable <methods>;
}

# Journal names are persisted. Clip/Note/Release are hand-coded JSON, without reflection.
-keep enum app.yanbo.Journal { *; }
-keepclassmembers class app.yanbo.Clip { <fields>; }
-keepclassmembers class app.yanbo.Note { <fields>; }
-keepclassmembers class app.yanbo.Release { <fields>; }
