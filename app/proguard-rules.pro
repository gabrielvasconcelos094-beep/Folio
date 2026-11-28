# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class app.folio.** {
    *** Companion;
}
-keepclasseswithmembers class app.folio.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.folio.**$$serializer { *; }

# Enums do app são lidos por nome via reflexão (DataStore <-> Settings) e usados
# como rotas de navegação tipadas: nunca remover nem renomear seus valores.
-keepclassmembers enum app.folio.** { *; }
-keep enum app.folio.** { *; }

# Rotas de navegação tipadas (Navigation Compose + kotlinx.serialization).
-keep,includedescriptorclasses class app.folio.ui.navigation.** { *; }
