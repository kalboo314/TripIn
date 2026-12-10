# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.njxzu.tripin.** {
    *** Companion;
}
-keepclasseswithmembers class com.njxzu.tripin.** {
    kotlinx.serialization.KSerializer serializer(...);
}
