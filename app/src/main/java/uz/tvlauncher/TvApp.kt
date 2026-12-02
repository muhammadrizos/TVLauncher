package uz.tvlauncher

import android.app.Application
import android.util.Log
import java.io.File

class TvApp : Application() {

    /** True while MainActivity is visible; checked by ReturnHomeService. */
    @Volatile var launcherVisible: Boolean = false

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
    }

    /** Writes the last crash to crash.log for the Diagnostics screen; never crashes itself. */
    private fun installCrashLogger() {
        try {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val f = File(filesDir, "crash.log")
                    if (f.length() > 100_000) f.delete()
                    f.appendText("${System.currentTimeMillis()} ${thread.name}\n${Log.getStackTraceString(throwable)}\n\n")
                } catch (t: Throwable) {
                    // ignore
                }
                previous?.uncaughtException(thread, throwable)
            }
        } catch (t: Throwable) {
            // keep default handler
        }
    }
}