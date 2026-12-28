package com.seamless.player.ui.common

import android.app.Activity
import android.app.Dialog
import android.os.Build
import android.provider.MediaStore
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.seamless.player.data.TrashEntry
import com.seamless.player.data.TrashStore
import com.seamless.player.data.Video
import com.seamless.player.util.Background

/** Registered at activity creation. Never request removal until the entire batch is recoverable. */
internal class TrashMove(private val host: AppCompatActivity, private val done: (Boolean) -> Unit) {
    private var pending = emptyList<TrashEntry>()
    private var progress: Dialog? = null

    init {
        host.lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) {
                // If the system still has the result, err on the side of recoverability.
                val copies = pending
                if (copies.isNotEmpty()) Background.run(work = { TrashStore.finish(copies, true) }, then = {})
                dismiss()
            }
        })
    }
    private val consent = host.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        complete(it.resultCode == Activity.RESULT_OK)
    }

    fun begin(videos: List<Video>) {
        if (progress != null || pending.isNotEmpty() || videos.isEmpty()) return
        check(Build.VERSION.SDK_INT >= 30)
        progress = AlertDialog.Builder(host).setTitle("Saving to Trash…")
            .setView(ProgressBar(host)).setCancelable(false).show()
        Background.run(work = { TrashStore.stage(host.applicationContext, videos) }, then = { batch ->
            pending = batch
            if (host.isFinishing || host.isDestroyed) {
                complete(false)
                return@run
            }
            dismiss()
            try {
                val request = MediaStore.createDeleteRequest(host.contentResolver, videos.map { it.uri })
                consent.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } catch (_: Exception) {
                complete(false, true)
            }
        }, onFailure = { complete(false, true) })
    }

    private fun dismiss() {
        if (!host.isDestroyed) progress?.dismiss()
        progress = null
    }

    private fun complete(ok: Boolean, failed: Boolean = false) {
        dismiss()
        val copies = pending
        pending = emptyList()
        Background.run(work = { TrashStore.finish(copies, ok) }, then = {
            if (!host.isFinishing && !host.isDestroyed) {
                if (failed) Toast.makeText(host, "Unable to save to Trash. Check free space and video access.", Toast.LENGTH_LONG).show()
                done(ok)
            }
        })
    }
}
