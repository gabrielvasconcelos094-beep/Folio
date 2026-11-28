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

# Classes instanciadas por reflexão por bibliotecas (o R8 não enxerga essas chamadas):
# - Glance cria o ActionCallback do widget pelo nome da classe;
# - WorkManager cria o Worker pelo nome da classe com (Context, WorkerParameters).
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Rotas de navegação tipadas (Navigation Compose + kotlinx.serialization).
-keep,includedescriptorclasses class app.folio.ui.navigation.** { *; }
