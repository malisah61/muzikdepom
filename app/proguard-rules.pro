# YouTube oynatıcı köprüsü JavaScript'ten adıyla çağrılır.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Yedek dosyasındaki alan adları sürümden sürüme aynı kalmalı.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.mehmetalisahin.muzikdepom.data.**$$serializer { *; }
-keepclassmembers class com.mehmetalisahin.muzikdepom.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.mehmetalisahin.muzikdepom.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
