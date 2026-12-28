package com.seamless.player.ui.settings

import android.os.Bundle
import android.net.Uri
import android.text.format.Formatter
import android.view.View
import android.widget.*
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
    private var remaining = emptyList<List<TrashEntry>>()
    private var restoredCount = 0
    private var restoreCount = 0
    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (remaining.isEmpty()) return@registerForActivityResult
        val group = remaining.first()
        remaining = remaining.drop(1)
        if (tree == null) nextFolder() else restoreGroup(group, tree)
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
        if (entries.isNotEmpty()) {
            content.addView(MaterialButton(this).apply {
                text = "Restore all"
                setOnClickListener {
                    AlertDialog.Builder(this@TrashActivity).setTitle("Restore all videos?")
                        .setMessage("Return all videos to their original folders. If a folder needs access, Android will ask you to select it.")
                        .setPositiveButton("Restore all") { _, _ -> restore(entries) }
                        .setNegativeButton(android.R.string.cancel, null).show()
                }
            })
            content.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Empty Trash"
                setOnClickListener { confirm(entries) }
            })
        }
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
                    setOnClickListener { restore(listOf(item)) }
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

    private fun restore(items: List<TrashEntry>) {
        if (working) return
        working = true
        restoredCount = 0
        restoreCount = items.size
        content.removeAllViews()
        content.addView(text("Restoring videos…", 18, true))
        content.addView(ProgressBar(this))
        restoreGroup(items, null)
    }

    private fun restoreGroup(items: List<TrashEntry>, tree: Uri?) {
        Background.run(work = {
            items.filter { item ->
                runCatching {
                    if (tree == null) TrashStore.restore(this, item)
                    else TrashStore.restoreToFolder(this, item, tree)
                }.isFailure
            }
        }, then = { failed ->
            if (isDestroyed || isFinishing) return@run
            restoredCount += items.size - failed.size
            if (tree == null) remaining = failed.groupBy { it.volume to it.path }.values.toList()
            nextFolder()
        })
    }

    private fun nextFolder() {
        if (remaining.isEmpty()) {
            val failed = restoreCount - restoredCount
            toast("Restored $restoredCount of $restoreCount" +
                if (failed > 0) ". Check storage and folder access. Unrestored videos stay in Trash until expiry." else "")
            working = false
            reload()
            return
        }
        val item = remaining.first().first()
        fun skip() {
            remaining = remaining.drop(1)
            nextFolder()
        }
        AlertDialog.Builder(this).setTitle("Select original folder")
            .setMessage("Android could not restore directly. Select this folder to retry:\n" + item.path)
            .setPositiveButton("Select folder") { _, _ ->
                try { pickFolder.launch(null) } catch (_: android.content.ActivityNotFoundException) { skip() }
            }
            .setNegativeButton("Skip") { _, _ -> skip() }
            .setOnCancelListener { skip() }.show()
    }
}
