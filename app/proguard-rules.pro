# kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class com.syedtechdevelopers.karachijobs.data.**$$serializer { *; }
-keepclassmembers class com.syedtechdevelopers.karachijobs.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.syedtechdevelopers.karachijobs.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor / OkHttp optional dependencies
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
