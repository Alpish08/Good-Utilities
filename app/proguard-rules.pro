# R8 rules for the release build.
#
# Only what the app reaches by name at runtime is listed here, each rule with its reason. Everything else is
# already covered: AGP keeps every component the merged manifest declares (activities, activity-aliases,
# services, receivers, providers) and the resources they point at, and each library in app/build.gradle.kts
# ships its own consumer rules (PdfBox-Android keeps its reflection-loaded SecurityHandlers and
# documentinterchange classes itself, and Media3, ML Kit, Coil, OkHttp, Haze, Compose, androidx and Shizuku
# all ship theirs).

# --- Shizuku ---------------------------------------------------------------------------------------------
# ShizukuShell is started by Shizuku in its own process from the class name passed in Shizuku.UserServiceArgs,
# so the name must survive obfuscation. Its AIDL stub travels with it.
-keep class com.tools.app.shizuku.ShizukuShell { *; }
-keep interface com.tools.app.shizuku.IShizukuShell { *; }
-keep class com.tools.app.shizuku.IShizukuShell$Stub { *; }

# --- JavaMail / IMAP (Briefs) ----------------------------------------------------------------------------
# javax.mail.Session builds its stores from META-INF/javamail.providers, instantiating the class each entry
# names (com.sun.mail.imap.IMAPStore, ...) through Class.forName. Renaming or removing them leaves Briefs
# unable to open a mailbox, with nothing to catch it at compile time.
-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-keep class javax.activation.** { *; }
-keep class myjava.awt.datatransfer.** { *; }
# JavaMail's provider lookup and javax.activation's command map reach for java.beans, which Android has no
# copy of. It is never called at runtime on a phone.
-dontwarn java.beans.**

# --- Platform members reached through reflection ---------------------------------------------------------
# App lock blurs its card with Samsung's SemBlurInfo, and Battery info reads the design capacity from
# com.android.internal.os.PowerProfile. Both are platform classes the compile SDK does not expose, so R8 sees
# them as missing even though every One UI phone has them.
-dontwarn android.view.SemBlurInfo
-dontwarn android.view.SemBlurInfo$Builder
-dontwarn com.android.internal.os.PowerProfile

# --- Enums restored by name ------------------------------------------------------------------------------
# Settings are read back with valueOf(...) from strings: SharedPreferences (App lock's Relock, the music
# downloader's Quality, the reader's Kind, GlowStyle, DictVariant, ScanScreen's Source) and the backup JSON.
# The constant names are the stored values, so they must not be renamed or shrunk away.
-keepclassmembers enum com.tools.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}
