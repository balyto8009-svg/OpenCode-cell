# Reglas básicas para una futura compilación release con R8.
# La app usa kotlinx.serialization para los payloads de sincronización.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.agencia.envios.**$$serializer { *; }
-keepclassmembers class com.agencia.envios.** {
    *** Companion;
}
-keepclasseswithmembers class com.agencia.envios.** {
    kotlinx.serialization.KSerializer serializer(...);
}
