# Le regole specifiche di Compose e Material 3 sono incluse nei rispettivi AAR.
# I componenti Android (Activity, Service, TileService) sono mantenuti tramite il manifest.
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# I nomi delle classi di azione dei servi vengono usati solo localmente.
-keep class com.tiltfold.privacy.** extends android.app.Service
