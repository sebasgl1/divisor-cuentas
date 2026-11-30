# Reglas de R8 para el paquete de Google Play.

# Datos guardados en el teléfono (JSON con kotlinx.serialization): no renombrar ni quitar sus clases,
# para que las copias de seguridad y los datos de versiones anteriores se sigan leyendo.
-keep class io.github.sebasgl1.divisorcuentas.data.** { *; }
-keepattributes *Annotation*, InnerClasses, Signature
-keepclassmembers class io.github.sebasgl1.divisorcuentas.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Para leer los errores que reporte Play.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
