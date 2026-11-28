# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.teleppapp.teleprompter.**$$serializer { *; }
-keepclassmembers class com.teleppapp.teleprompter.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# PdfBox-Android
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
