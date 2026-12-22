package net.bombonato.mcpushtester.rnu

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import androidx.core.content.IntentCompat

/**
 * `SFMCSdk.configure` só pode ser chamado uma vez por processo. Para aplicar novas credenciais,
 * esta Activity roda em outro processo (`:restart`), abre o app de novo e mata o processo principal.
 */
class RestartActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val next = IntentCompat.getParcelableExtra(intent, EXTRA_NEXT, Intent::class.java)
        val mainPid = intent.getIntExtra(EXTRA_PID, -1)

        next?.let { startActivity(it) }
        if (mainPid > 0) Process.killProcess(mainPid)
        finish()
        Runtime.getRuntime().exit(0)
    }

    companion object {
        private const val EXTRA_NEXT = "next"
        private const val EXTRA_PID = "pid"

        fun restart(context: Context) {
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) ?: return
            val intent = Intent(context, RestartActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_NEXT, launch)
                .putExtra(EXTRA_PID, Process.myPid())
            context.startActivity(intent)
        }
    }
}
