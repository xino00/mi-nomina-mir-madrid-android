# Keep annotations and inner classes metadata for kotlinx.serialization in R8 full mode.
# Standard kotlinx.serialization rules (Companion fields, serializer(), INSTANCE, descriptor field,
# -dontnote kotlinx.serialization.**, -dontwarn ClassValueReferences) are already bundled by
# kotlinx-serialization-common.pro and kotlinx-serialization-r8.pro.
-keepattributes *Annotation*, InnerClasses

# Keep generated serializers and @Serializable models strictly inside es.sermas.nominamir.**.
# Avoid global `implements KSerializer` or wildcard `Companion` keeps, which retain unused
# kotlinx.serialization built-ins as well as ViewModel/Repository companions.
-keep,includedescriptorclasses class es.sermas.nominamir.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class es.sermas.nominamir.** { *; }

# Keep enum lookup methods for name-based serialization.
-keepclassmembers enum es.sermas.nominamir.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
