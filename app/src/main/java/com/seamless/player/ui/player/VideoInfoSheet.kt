package com.seamless.player.ui.player

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.os.Build
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.media3.common.Format
import com.seamless.player.R
import com.seamless.player.data.Video
import com.seamless.player.databinding.SheetVideoInfoBinding
import com.seamless.player.ui.common.MediaInfo
import com.seamless.player.util.formatDuration
import java.util.Locale

internal class VideoInfoSheet(
    private val activity: PlayerActivity,
    private val format: Format?,
    private val audio: String?,
    private val subtitles: String?,
) {
    private val b = SheetVideoInfoBinding.inflate(activity.layoutInflater)

    fun show(video: Video): Dialog {
        val dialog = FloatingSheet.create(activity, b.root)
        bind(if (video.id < 0 && video.uri.scheme == "content") video.copy(name = "—") else video)
        b.close.setOnClickListener { dialog.dismiss() }
        b.more.setOnClickListener {
            b.details.isVisible = !b.details.isVisible
            val arrow = if (b.details.isVisible) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down
            b.more.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, arrow, 0)
            if (b.details.isVisible) b.scroll.post { b.scroll.smoothScrollTo(0, b.more.top) }
        }
        b.copy.setOnClickListener {
            val clip = ClipData.newPlainText(activity.getString(R.string.info_title), b.details.text)
            activity.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(activity, R.string.info_copied, Toast.LENGTH_SHORT).show()
        }
        dialog.show()
        return dialog
    }

    fun bind(item: Video) {
        b.filename.text = item.name
        b.folder.text = item.relativePath.ifBlank { item.folderName }.trimEnd('/').replace("/", " / ")
        b.folder.isVisible = b.folder.text.isNotEmpty()
        b.resolution.text = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else "—"
        b.duration.text = if (item.durationMs > 0) formatDuration(item.durationMs) else "—"
        b.size.text = if (item.sizeBytes > 0) Formatter.formatFileSize(activity, item.sizeBytes) else "—"
        val codec = format?.sampleMimeType?.substringAfter('/')?.uppercase(Locale.ROOT)
        val fps = format?.frameRate?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.2f fps", it) }
        b.video.text = listOfNotNull(codec, fps).joinToString("  ·  ").ifBlank { "—" }
        b.audio.text = audio ?: activity.getString(R.string.info_none)
        b.subtitles.text = subtitles ?: activity.getString(R.string.info_none)
        b.details.text = MediaInfo.details(activity, item, format, audio, subtitles)
    }

    companion object {
        fun resolve(resolver: ContentResolver, item: Video): Video {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            resolver.query(item.uri, columns, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getColumnIndex(columns[0])
                    val size = cursor.getColumnIndex(columns[1])
                    return item.copy(
                        name = if (name >= 0) cursor.getString(name) ?: "—" else "—",
                        sizeBytes = if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size) else 0L,
                    )
                }
            }
            return item.copy(name = "—")
        }
    }
}
