# Preserve Room metadata and generated database entry points under R8.
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# ViewModel is instantiated by the lifecycle ViewModel factory.
-keep class com.rider.smartphoneaudit.feature.screens.DeviceDiagnosticsViewModel { *; }
