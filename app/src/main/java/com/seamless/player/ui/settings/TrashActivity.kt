package com.seamless.player.ui.settings

import android.os.Bundle
import android.provider.MediaStore
import android.text.format.Formatter
import android.view.View
import android.widget.*
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.seamless.player.R
import com.seamless.player.SeamlessApp
import com.seamless.player.data.TrashEntry
import com.seamless.player.data.TrashStore
import com.seamless.player.ui.common.AppLock
import com.seamless.player.ui.common.ThemeManager
import com.seamless.player.util.Background
import com.seamless.player.util.applyBottomAndSideInsets
import com.seamless.player.util.applyTopSystemInset

class TrashActivity : AppCompatActivity() {
    private val prefs get() = (application as SeamlessApp).prefs
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private lateinit var content: LinearLayout
    private var unlocked = false
    private var working = false
    private val recover = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == RESULT_OK) toast("Restored from device trash")
    }

    override fun onCreate(state: Bundle?) {
        ThemeManager.applyAccent(this, prefs.accentColor)
        super.onCreate(state)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(MaterialToolbar(this).apply {
            title = "Trash"
            setNavigationIcon(R.drawable.ic_back)
            setNavigationOnClickListener { finish() }
        }, -1, dp(58))
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(24))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, -1, -1)
        setContentView(root)
        root.applyTopSystemInset()
        scroll.applyBottomAndSideInsets()
        reload()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun reload() {
        Background.run(work = { TrashStore.list(this) }, then = { entries ->
            if (isFinishing || isDestroyed) return@run
            if (!unlocked && entries.any { prefs.isFolderLocked(it.path) }) {
                AppLock.forFolder(this, "Trash", onSuccess = {
                    unlocked = true
                    render(entries)
                }, onFailure = { finish() })
            } else render(entries)
        })
    }

    private fun text(value: String, size: Int, strong: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        if (strong) setTypeface(typeface, android.graphics.Typeface.BOLD) else alpha = .76f
        setPadding(0, dp(5), 0, dp(5))
    }

    private fun render(entries: List<TrashEntry>) {
        content.removeAllViews()
        val bytes = Formatter.formatFileSize(this, entries.sumOf { it.bytes })
        content.addView(text(if (entries.isEmpty()) "Trash is empty" else
            "${entries.size} ${if (entries.size == 1) "video" else "videos"}  ·  $bytes", 22, true))
        content.addView(text("Restore videos within 7 days. Clearing app data or uninstalling Seamless also empties this Trash.", 14))
        if (entries.isNotEmpty()) content.addView(MaterialButton(this).apply {
            text = "Empty Trash"
            setOnClickListener { confirm(entries) }
        })
        content.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Check device trash"
            setOnClickListener { legacy() }
        })
        for (item in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.picker_row_bg)
                setPadding(dp(16), dp(12), dp(16), dp(8))
            }
            row.addView(text(item.name, 16, true))
            val expiry = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,
                java.text.DateFormat.SHORT).format(java.util.Date(item.expires))
            row.addView(text("${item.path}  ·  ${Formatter.formatFileSize(this, item.bytes)}\nExpires $expiry", 13))
            row.addView(LinearLayout(this).apply {
                gravity = android.view.Gravity.END
                addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "Delete forever"
                    setTextColor(0xffdf464c.toInt())
                    setOnClickListener { confirm(listOf(item)) }
                })
                addView(MaterialButton(context).apply {
                    text = "Restore"
                    setOnClickListener { runChange { "Restored to " + TrashStore.restore(this@TrashActivity, item) } }
                })
            })
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        }
    }

    private fun confirm(items: List<TrashEntry>) {
        AlertDialog.Builder(this).setTitle("Delete permanently?")
            .setMessage((if (items.size == 1) items.first().name else "${items.size} videos") + "\nThis cannot be undone.")
            .setPositiveButton("Delete forever") { _, _ ->
                runChange {
                    val removed = items.count { it.dir.deleteRecursively() }
                    "Deleted $removed of ${items.size}"
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun runChange(work: () -> String) {
        if (working) return
        working = true
        content.removeAllViews()
        content.addView(ProgressBar(this))
        Background.run(work = { runCatching(work).getOrDefault("Could not finish. Check free space and try again.") },
            then = {
                working = false
                if (!isDestroyed && !isFinishing) { toast(it); reload() }
            })
    }

    // Earlier releases used Android trash. Its rows have no reliable Seamless provenance.
    // Keep them separate and restore-only, even when the user empties Seamless Trash.
    private fun legacy() {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        Background.run(work = {
            val options = Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY) }
            val excluded = prefs.foldersExcludedFromFeed
            val rows = mutableListOf<Pair<String, android.net.Uri>>()
            contentResolver.query(collection, arrayOf("_id", "_display_name", "relative_path"), options, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val path = cursor.getString(2) ?: continue
                    if (excluded.none { path.startsWith(it) }) {
                        rows += cursor.getString(1).orEmpty() to android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))
                    }
                }
            }
            rows
        }, then = { rows ->
            if (isDestroyed || isFinishing) return@run
            if (rows.isEmpty()) toast("No accessible videos found. Also check your gallery’s Trash.")
            else AlertDialog.Builder(this).setTitle("Device trash · select to restore")
                .setItems(rows.map { it.first }.toTypedArray()) { _, i ->
                    runCatching {
                        val request = MediaStore.createTrashRequest(contentResolver, listOf(rows[i].second), false)
                        recover.launch(IntentSenderRequest.Builder(request.intentSender).build())
                    }.onFailure { toast("Try restoring this video in your gallery.") }
                }.setNegativeButton(android.R.string.cancel, null).show()
        }, onFailure = { toast("Device trash unavailable. Check your gallery.") })
    }
}
