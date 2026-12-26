package com.blacklabs.linkbin.backup

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.blacklabs.linkbin.MainActivity

/** Runs in :restore so the new activity cannot accidentally reuse the old Room instance. */
class RestoreActivity : Activity() {
    private var launched = false
    private fun reopen() = runOnUiThread {
        if (!launched && !isFinishing) {
            launched = true
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val pad = (32 * resources.displayMetrics.density).toInt()
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            addView(TextView(context).apply {
                text = "Restoring LinkBin…"
                gravity = Gravity.CENTER
                textSize = 22f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            addView(ProgressBar(context).apply {
                isIndeterminate = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = pad / 2; bottomMargin = pad / 2; gravity = Gravity.CENTER_HORIZONTAL }
            })
            addView(TextView(context).apply {
                text = "Finishing up — LinkBin will reopen in a moment."
                gravity = Gravity.CENTER
                textSize = 14f
            })
        })
        val parent = intent.extras?.getBinder("parent")
        if (parent == null || !parent.isBinderAlive) return reopen()
        try {
            parent.linkToDeath({ reopen() }, 0)
            val data = android.os.Parcel.obtain()
            try { parent.transact(IBinder.FIRST_CALL_TRANSACTION, data, null, IBinder.FLAG_ONEWAY) }
            finally { data.recycle() }
        } catch (_: android.os.RemoteException) { reopen() }
    }
}
