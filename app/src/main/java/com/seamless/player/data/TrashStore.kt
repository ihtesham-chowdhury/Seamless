package com.seamless.player.data

import android.app.job.*
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Col
import com.seamless.player.util.Background
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal data class TrashEntry(val dir: File, val name: String, val path: String,
    val mime: String, val bytes: Long, val created: Long, val volume: String = MediaStore.VOLUME_EXTERNAL_PRIMARY) {
    val file get() = File(dir, "video")
    val expires get() = created + 7L * 24 * 60 * 60 * 1000
    fun expired(now: Long) = now >= expires
}

/** Access only on the serial storage executor. Device-wide trash is never purged here. */
internal object TrashStore {
    private const val JOB = 71304
    private val busy = mutableSetOf<File>()
    private fun root(c: Context) = File(c.noBackupFilesDir, "video-trash")

    private fun schedule(c: Context) {
        val scheduler = c.getSystemService(JobScheduler::class.java)
        if (scheduler.getPendingJob(JOB) == null) {
            check(scheduler.schedule(JobInfo.Builder(JOB, ComponentName(c, TrashCleanup::class.java))
                .setPeriodic(3600000L).setPersisted(true).build()) == JobScheduler.RESULT_SUCCESS)
        }
    }

    fun stage(c: Context, videos: List<Video>): List<TrashEntry> {
        val root = root(c)
        check(root.isDirectory || root.mkdirs())
        schedule(c)
        val staged = mutableListOf<TrashEntry>()
        try {
            for (v in videos) {
                val volume = c.contentResolver.query(v.uri, arrayOf(Col.VOLUME_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
                val e = TrashEntry(File(root, UUID.randomUUID().toString()), v.name,
                    v.relativePath, c.contentResolver.getType(v.uri) ?: "video/mp4",
                    v.sizeBytes, System.currentTimeMillis(), volume)
                check(e.bytes > 0 && root.usableSpace > e.bytes + 4194304 && e.dir.mkdir())
                staged += e
                busy += e.dir
                requireNotNull(c.contentResolver.openInputStream(v.uri)).use { input ->
                    e.file.outputStream().use { out ->
                        check(input.copyTo(out, 262144) == e.bytes)
                        out.fd.sync()
                    }
                }
                check(e.file.length() == e.bytes)
                val json = JSONObject().put("name", e.name).put("path", e.path)
                    .put("mime", e.mime).put("size", e.bytes).put("created", e.created).put("volume", e.volume)
                val temp = File(e.dir, "pending")
                temp.outputStream().use {
                    it.write(json.toString().toByteArray())
                    it.fd.sync()
                }
                check(temp.renameTo(File(e.dir, "meta")))
            }
            return staged
        } catch (error: Exception) {
            finish(staged, false)
            throw error
        }
    }

    fun finish(entries: List<TrashEntry>, keep: Boolean) {
        entries.forEach {
            busy.remove(it.dir)
            if (!keep) it.dir.deleteRecursively()
        }
    }

    fun list(c: Context): List<TrashEntry> {
        val now = System.currentTimeMillis()
        val root = root(c)
        val entries = root.listFiles().orEmpty().mapNotNull { folder ->
            if (folder in busy) return@mapNotNull null
            val meta = File(folder, "meta")
            if (!meta.exists()) {
                // Interrupted before the delete request could be launched.
                folder.deleteRecursively()
                return@mapNotNull null
            }
            val entry = runCatching {
                val obj = JSONObject(meta.readText())
                TrashEntry(folder, obj.getString("name"), obj.getString("path"),
                    obj.getString("mime"), obj.getLong("size"), obj.getLong("created"), obj.optString("volume", MediaStore.VOLUME_EXTERNAL_PRIMARY))
            }.getOrNull() ?: return@mapNotNull null
            if (entry.expired(now)) {
                folder.deleteRecursively()
                null
            } else entry
        }
        if (root.listFiles()?.isEmpty() == true) c.getSystemService(JobScheduler::class.java).cancel(JOB)
        else if (entries.isNotEmpty()) runCatching { schedule(c) }
        return entries.sortedByDescending { it.created }
    }

    fun restoreToFolder(c: Context, item: TrashEntry, tree: android.net.Uri) {
        check(!item.expired(System.currentTimeMillis()) && item.file.length() == item.bytes)
        val doc = android.provider.DocumentsContract.getTreeDocumentId(tree)
        val storage = if (item.volume == MediaStore.VOLUME_EXTERNAL_PRIMARY) "primary" else item.volume
        require(tree.authority == "com.android.externalstorage.documents" &&
            doc.substringBefore(':').equals(storage, true) &&
            doc.substringAfter(':').trim('/') == item.path.trim('/'))
        val folder = requireNotNull(androidx.documentfile.provider.DocumentFile.fromTreeUri(c, tree))
        check(folder.findFile(item.name) == null)
        val dest = requireNotNull(folder.createFile(item.mime, item.name))
        try {
            requireNotNull(c.contentResolver.openOutputStream(dest.uri)).use { out ->
                item.file.inputStream().use { check(it.copyTo(out, 262144) == item.bytes) }
            }
            check(dest.length() == item.bytes)
        } catch (error: Exception) {
            dest.delete()
            throw error
        }
        item.dir.deleteRecursively()
    }

    fun restore(c: Context, item: TrashEntry): String {
        check(!item.expired(System.currentTimeMillis()) && item.file.length() == item.bytes)
        val resolver = c.contentResolver
        val collection = MediaStore.Video.Media.getContentUri(item.volume)
        fun insert(path: String) = resolver.insert(collection, ContentValues().apply {
            put(Col.DISPLAY_NAME, item.name)
            put(Col.MIME_TYPE, item.mime)
            put(Col.RELATIVE_PATH, path)
            put(Col.IS_PENDING, 1)
        })
        val folder = item.path
        check(folder.isNotBlank())
        val uri = requireNotNull(insert(folder))
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { output ->
                item.file.inputStream().use { check(it.copyTo(output, 262144) == item.bytes) }
            }
            check(resolver.update(uri, ContentValues().apply { put(Col.IS_PENDING, 0) }, null, null) == 1)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        item.dir.deleteRecursively()
        return folder
    }
}

class TrashCleanup : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Background.run(work = { TrashStore.list(this) },
            then = { jobFinished(params, false) }, onFailure = { jobFinished(params, true) })
        return true
    }
    override fun onStopJob(params: JobParameters) = true
}
