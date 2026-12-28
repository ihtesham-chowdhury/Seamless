package com.seamless.player.data

import android.content.Context
import com.seamless.player.ui.MainActivity
import com.seamless.player.util.Background

/** Main-thread only. Never persist media or share results across different visibility rules. */
internal class GridSnapshots<T> {
    private val scans = linkedMapOf<Set<String>, List<T>>()

    fun read(excluded: Set<String>): List<T>? = scans[excluded]

    fun save(excluded: Set<String>, items: List<T>) {
        scans.remove(excluded)
        scans[excluded.toSet()] = items
        // Library and Shorts can have different exclusions when folders are locked.
        if (scans.size > 2) scans.remove(scans.keys.first())
    }

    fun clear() = scans.clear()
}

/** One request owner per screen. The application shares only immutable lists, never Views. */
internal class GridRefresh {
    private var generation = 0

    fun cancel() { generation++ }

    fun load(
        context: Context,
        exclusions: () -> Set<String>,
        display: (List<Video>) -> Unit,
        loading: (Boolean) -> Unit,
        failed: () -> Unit,
    ) {
        val request = ++generation
        val app = context.applicationContext
        if (!MainActivity.hasVideoPermission(app)) {
            cache.clear()
            loading(false)
            display(emptyList())
            return
        }
        val key = exclusions().toSet()
        val previous = cache.read(key)
        loading(previous == null)
        if (previous != null) display(previous)
        fun current(): Boolean {
            if (request != generation) return false
            if (!MainActivity.hasVideoPermission(app)) {
                cache.clear()
                loading(false)
                display(emptyList())
                return false
            }
            return key == exclusions()
        }
        Background.run(
            work = {
                val fresh = MediaLibrary.queryAll(app, key, requireCursor = true)
                // Compare on the worker so a no-op scan costs no extra adapter pass.
                if (fresh == previous) previous else fresh
            },
            then = { videos ->
                if (current()) {
                    cache.save(key, videos)
                    loading(false)
                    if (videos !== previous) display(videos)
                }
            },
            onFailure = {
                if (current()) {
                    loading(false)
                    if (previous == null) failed()
                }
            },
        )
    }

    companion object {
        private val cache = GridSnapshots<Video>()
    }
}
