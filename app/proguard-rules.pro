# Keep Kotlin metadata and kotlinx.serialization annotations for R8 full mode
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep kotlinx.serialization Companion objects and serializer() accessors
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep generated $serializer classes and Companion factories for all @Serializable types
-keep,includedescriptorclasses class es.sermas.nominamir.core.**$$serializer { *; }
-keep,includedescriptorclasses class es.sermas.nominamir.**$$serializer { *; }

-keepclassmembers class es.sermas.nominamir.core.** {
    *** Companion;
}
-keepclassmembers class es.sermas.nominamir.** {
    *** Companion;
}

-if @kotlinx.serialization.Serializable class es.sermas.nominamir.core.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class es.sermas.nominamir.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

-if @kotlinx.serialization.Serializable class es.sermas.nominamir.core.** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class es.sermas.nominamir.** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep enum entries/values for serialization by name
-keepclassmembers enum es.sermas.nominamir.core.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum es.sermas.nominamir.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Retain @Serializable classes and fields in app/core namespaces
-keep @kotlinx.serialization.Serializable class es.sermas.nominamir.core.** { *; }
-keep @kotlinx.serialization.Serializable class es.sermas.nominamir.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}

# Keep KSerializer implementations used reflectively by kotlinx.serialization
-keepnames class kotlinx.serialization.internal.**
-keep,includedescriptorclasses class * implements kotlinx.serialization.KSerializer {
    public <init>(...);
    public static final ** INSTANCE;
}
