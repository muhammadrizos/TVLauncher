package uz.tvlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Only after a normal (unlocked) boot. On Android 10+ this start may be blocked,
        // which is fine: the HOME role makes the system start us anyway.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        try {
            val i = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            context.startActivity(i)
        } catch (t: Throwable) {
            Log.w("TVLauncher", "boot start blocked (normal on Android 10+): ${t.message}")
        }
    }
}