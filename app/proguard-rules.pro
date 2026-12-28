# CaseLib keep rules for the optimised (release) build.
# Room entities and DAOs are generated code; keep the app's data classes intact to be safe.
-keep class com.nucmed.caselib.data.** { *; }
-keep class com.nucmed.caselib.CaseLibApp { *; }
# Keep line numbers so crash reports stay readable
-keepattributes SourceFile,LineNumberTable
