# R8 keep rules for VeilCam
-dontwarn kotlin.annotations.jvm.**
-dontwarn com.googlecode.tesseract.android.**
-dontwarn com.google.errorprone.annotations.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class io.appfactory.veilcam.data.backup.** { *; }
