package com.tools.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle

/**
 * Every "share to Good Utilities" target lands here first (the share aliases point at it), then hands the share on.
 * Many apps share with a new-task flag: with Good Utilities already running, Android then only brought its task to
 * the front and dropped the shared file, because the share alias isn't the component the task was started with. This
 * screen has a task of its own, so it always starts; it forwards the share to the right screen with flags that make
 * Android deliver it to the running one (onNewIntent), keeping the read permission for the shared file, and closes.
 */
class ShareHandoff : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val alias = intent.component?.className.orEmpty()
        val target = if (alias.endsWith(".JapaneseShare")) com.tools.app.japanese.JapaneseReaderActivity::class.java else MainActivity::class.java
        val forward = Intent(intent)
            .setComponent(ComponentName(this, target))
            .putExtra(EXTRA_SHARED_VIA, alias)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Started in its own task (a new-task share): send it on into the app's task, to the running screen.
        // Started inside the sharing app's task: open the screen there, as before.
        if (isTaskRoot) forward.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        runCatching { startActivity(forward) }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        /** The share alias a forwarded share came through (e.g. `com.tools.app.PrintShare`). */
        const val EXTRA_SHARED_VIA = "com.tools.app.SHARED_VIA"

        /** Whether [intent] is a share that came through the alias ending in `.`[name]. */
        fun via(intent: Intent?, name: String): Boolean =
            intent?.component?.className?.endsWith(".$name") == true || intent?.getStringExtra(EXTRA_SHARED_VIA)?.endsWith(".$name") == true
    }
}
