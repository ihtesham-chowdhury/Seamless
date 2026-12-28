package com.seamless.player.ui.shorts

import kotlin.math.roundToInt
import androidx.recyclerview.widget.RecyclerView
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.seamless.player.R
import com.seamless.player.SeamlessApp
import com.seamless.player.data.MediaLibrary
import com.seamless.player.data.NavStyle
import com.seamless.player.data.Prefs
import com.seamless.player.data.ShortsFilter
import com.seamless.player.data.ShortsLayout
import com.seamless.player.data.ShortsQuery
import com.seamless.player.data.ShortsSource
import com.seamless.player.data.Video
import com.seamless.player.data.VideoFolder
import com.seamless.player.databinding.FragmentShortsBinding
import com.seamless.player.ui.common.SortLabels
import com.seamless.player.ui.common.ViewChoice
import com.seamless.player.ui.common.ViewOptionsSheet
import com.seamless.player.ui.library.VideoAdapter
import com.seamless.player.ui.nav.GlassView
import com.seamless.player.data.GridRefresh
import com.seamless.player.util.applyFloatingNavInset

/**
 * The Shorts tab.
 *
 * Two shapes, decided by a setting rather than by a question asked on arrival.
 *
 * **Whole device** — the default, and the one with nothing to set up. The tab is a wall of
 * every clip that qualifies; tapping one opens the feed on it. An earlier version opened the
 * feed automatically and left this screen with nothing on it but a sentence explaining that
 * it had, which made the tab impossible to leave: backing out of the feed landed here and
 * was sent straight back in.
 *
 * **Chosen folders** — a checklist of folders and a button. Here the choosing is the point
 * of the mode, so it is asked every time on purpose.
 *
 * The wall itself comes in three presentations — masonry, grid, list — which are three ways
 * of drawing the same list of clips and nothing more. Changing between them re-lays out what
 * is already in memory; it never re-reads MediaStore, and it never touches the thumbnail
 * cache, so switching costs a layout pass rather than a load.
 *
 * The feed is a separate, portrait-locked activity rather than a tab, so it can go properly
 * fullscreen without a bottom bar sitting over the video.
 */
class ShortsTabFragment : Fragment() {

    private var binding: FragmentShortsBinding? = null
    private lateinit var prefs: Prefs

    private var allVideos: List<Video> = emptyList()

    /** The clips currently on show, sorted. Kept so a layout change can re-submit without
     *  going back to MediaStore. */
    private var clips: List<Video> = emptyList()

    /** Folder mode: which folders to draw from. */
    private val folderAdapter = ShortsSourceAdapter { folder, checked ->
        prefs.shortsFolders = if (checked) prefs.shortsFolders + folder.path
        else prefs.shortsFolders - folder.path
        updateCount(animate = true)
    }

    /** Masonry and grid: the wall. */
    private val tileAdapter = ShortsTileAdapter(
        isFavourite = { video -> prefs.isFavourite(video.id) },
        onClick = { video -> openFeedAt(video) },
    )

    /** List: the same clips as rows, for anyone who wants the names and the sizes. */
    private val rowAdapter = VideoAdapter(
        onClick = { video -> openFeedAt(video) },
        isPinned = { false },
        showFolder = true,
        selectable = false,
    )

    private val wholeDevice: Boolean
        get() = prefs.shortsSource == ShortsSource.WHOLE_DEVICE

    /**
     * What the list is already laid out as.
     *
     * Handing a RecyclerView a new LayoutManager throws away where you were, and onStart runs
     * every time you come back from the feed. Rebuilding it only when the answer has actually
     * changed is the difference between returning to the clip you tapped and returning to the
     * top of a thousand of them.
     */
    private var appliedLayout: ShortsLayout? = null
    private var folders = emptyList<VideoFolder>()
    private var onlySelected = false
    private var showingFolders = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        prefs = (requireActivity().application as SeamlessApp).prefs
        val b = FragmentShortsBinding.inflate(inflater, container, false)
        binding = b

        showingFolders = false
        appliedLayout = null
        b.play.setOnClickListener { openFeed() }
        b.btnShuffleAll.setOnClickListener { openFeed() }
        b.btnViewOptions.setOnClickListener { showViewOptions() }

        // Set once. Checking a chip in code fires this too, which is why it bails when the
        // value has not actually moved rather than juggling the listener on and off.
        b.filters.setOnCheckedStateChangeListener { _, checked ->
            val wanted = filterFor(checked.firstOrNull() ?: return@setOnCheckedStateChangeListener)
            if (wanted == prefs.shortsFilter) return@setOnCheckedStateChangeListener
            prefs.shortsFilter = wanted
            showClips()
            binding?.list?.scrollToPosition(0)
        }

        // A tile's height is a fraction of a column's width, so the wall cannot be measured
        // until the list has been. Guarded on the value actually changing, or a rebind would
        // trigger the layout that triggered it.
        b.list.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            val inner = view.width - view.paddingStart - view.paddingEnd
            if (inner <= 0) return@addOnLayoutChangeListener
            val width = inner / COLUMNS
            if (width == tileAdapter.columnWidth) return@addOnLayoutChangeListener
            tileAdapter.columnWidth = width
            // Posted: a notify during a layout pass is refused by RecyclerView.
            view.post { if (binding != null) tileAdapter.submit(clips) }
        }

        applySourceMode()

        // Room for the floating navigation capsule, given to whichever view actually
        // reaches the bottom of the screen: the wall scrolls under the glass, but the
        // folder mode's button has to sit clear of it. Applied once, from the mode this
        // fragment was built in — changing the mode in Settings and coming back builds a
        // new one.
        if (wholeDevice) b.list.applyFloatingNavInset() else setupFolders(b)
        dressTopPanel(b)
        return b.root
    }

    /**
     * The canopy the title and quick views hang in, and the room the list leaves for it.
     *
     * The wall runs the full height of the screen, so the status bar's room is the panel's to
     * hold rather than the container's. The list is padded by the content's height and not the
     * canopy's: the canopy runs on past the quick views so its lower edge can dissolve over the
     * first row of clips, instead of ending in a line above them.
     *
     * The canopy's material follows the navigation style, and so do the shortcut capsule and
     * the quick views, so choosing a style for the bar is choosing a personality for the tab.
     */
    private fun dressTopPanel(b: FragmentShortsBinding) {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val style = prefs.appliedNavStyle
        // Every style's canopy is a view of the wall, the island's included; it only blurs less.
        b.backdrop.capturing = true
        b.topGlass.corners = GlassView.Corners.CANOPY
        b.topGlass.source = b.backdrop
        b.topGlass.configure(style, night)
        b.backdrop.onBackdropChanged = { binding?.topGlass?.invalidate() }
        styleShortcuts(style, night)
        styleChips(style, night)
        // Secondary to the title, but read rather than glanced at.
        b.count.alpha = COUNT_ALPHA

        ViewCompat.setOnApplyWindowInsetsListener(b.panelContent) { content, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            content.updatePadding(top = bars.top)
            insets
        }
        b.panelContent.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top == oldBottom - oldTop) return@addOnLayoutChangeListener
            val list = binding?.list ?: return@addOnLayoutChangeListener
            // Half the screen is more header than any title and one row of chips can honestly
            // need, so anything beyond that is a measuring mistake rather than a tall header,
            // and padding the list by it would put every clip below the fold. It did exactly
            // that once; the cap means a mistake costs a gap rather than an empty screen.
            val most = list.height / 2
            val room = bottom - top
            list.updatePadding(top = if (most > 0) room.coerceAtMost(most) else room)
        }

        // Lighter while the wall rests at the top, firmer once clips pass beneath the title, so
        // the title stays readable over whatever is under it. A paint alpha on a view the scroll
        // is already redrawing.
        b.list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val settle = CANOPY_SETTLE_DP * resources.displayMetrics.density
                binding?.topGlass?.strength = recyclerView.computeVerticalScrollOffset() / settle
            }
        })
    }

    /**
     * The shortcut capsule, in the canopy's own material and one step quieter than the chosen
     * quick view: frosted and a touch brighter than the canopy, a dark neutral pebble beside the
     * accent island, or clear glass with a hairline of light along its edge.
     */
    private fun styleShortcuts(style: NavStyle, night: Boolean) {
        val b = binding ?: return
        val density = resources.displayMetrics.density
        val (fill, edge) = when (style) {
            NavStyle.GLASS ->
                (if (night) 0x24FFFFFF else 0x99FFFFFF.toInt()) to (if (night) 0x2EFFFFFF else 0x14000000)
            NavStyle.ISLAND ->
                (if (night) 0x61000000 else 0x8CFFFFFF.toInt()) to (if (night) 0x14FFFFFF else 0x0F000000)
            NavStyle.LIQUID ->
                (if (night) 0x12FFFFFF else 0x4DFFFFFF) to (if (night) 0x47FFFFFF else 0xB3FFFFFF.toInt())
        }
        b.toolbarActions.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = CAPSULE_RADIUS_DP * density
            setColor(fill)
            setStroke(density.roundToInt().coerceAtLeast(1), edge)
        }
    }

    /**
     * The quick views, coloured from the navigation style, so both ends of the screen agree
     * about what the app is made of: the accent pill of the frosted bar, the island's filled
     * capsule on a hairline, or liquid glass's clear chip with accent lettering.
     */
    private fun styleChips(style: NavStyle, night: Boolean) {
        val b = binding ?: return
        val context = requireContext()
        val density = resources.displayMetrics.density
        val selection = ContextCompat.getColor(context, R.color.nav_island)
        val onSelection = ContextCompat.getColor(context, R.color.nav_on_island)
        val muted = ContextCompat.getColor(context, R.color.nav_ink_muted)
        val ink = ContextCompat.getColor(context, R.color.nav_ink)
        val accent = ContextCompat.getColor(context, R.color.nav_accent)

        val look = when (style) {
            // Quiet chips and one modest accent pill, as on the frosted bar.
            NavStyle.GLASS -> ChipLook(
                fillOn = selection,
                fillOff = ColorUtils.setAlphaComponent(ink, if (night) 0x17 else 0x0F),
                textOn = onSelection,
                textOff = muted,
                strokeOn = Color.TRANSPARENT,
                strokeOff = Color.TRANSPARENT,
                strokeWidth = 0f,
            )
            // The strongest accent of the three on the chosen chip, and the rest almost nothing:
            // one island of colour in a neutral row, which is the bar's own idea.
            NavStyle.ISLAND -> ChipLook(
                fillOn = selection,
                fillOff = Color.TRANSPARENT,
                textOn = onSelection,
                textOff = muted,
                strokeOn = Color.TRANSPARENT,
                strokeOff = ColorUtils.setAlphaComponent(muted, 0x2E),
                strokeWidth = density,
            )
            // Barely-there glass, and a chosen chip that reads as a lens: brighter glass with the
            // accent in its lettering and along its edge, rather than a solid fill.
            NavStyle.LIQUID -> ChipLook(
                fillOn = ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x2E else 0xB8),
                fillOff = ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x12 else 0x52),
                // Light glass is nearly white, so the accent is taken a step darker on it.
                textOn = if (night) accent else ColorUtils.blendARGB(accent, Color.BLACK, 0.18f),
                textOff = ColorUtils.setAlphaComponent(ink, 0xCC),
                strokeOn = ColorUtils.setAlphaComponent(accent, if (night) 0x99 else 0xB3),
                strokeOff = ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x29 else 0x99),
                strokeWidth = 1.2f * density,
            )
        }

        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked),
        )
        listOf(b.chipAll, b.chipRecent, b.chipFavourites, b.chipLongest).forEach { chip ->
            chip.chipBackgroundColor = ColorStateList(states, intArrayOf(look.fillOn, look.fillOff))
            chip.setTextColor(ColorStateList(states, intArrayOf(look.textOn, look.textOff)))
            chip.chipStrokeColor = ColorStateList(states, intArrayOf(look.strokeOn, look.strokeOff))
            chip.chipStrokeWidth = look.strokeWidth
            // The selection is said by the fill, as it is in the navigation bar; a tick as well
            // is one answer too many, and it makes the chip jump wider when it is chosen.
            chip.isCheckedIconVisible = false
            chip.rippleColor = ColorStateList.valueOf(ColorUtils.setAlphaComponent(ink, 0x1F))
        }
    }

    override fun onStart() {
        super.onStart()
        // Both can have changed elsewhere: the mode in Settings, a favourite in the feed.
        applySourceMode()
        load()
    }

    /**
     * Plays the current quick view in a fresh random order.
     *
     * The chip goes with it. Shuffling "everything" from a screen showing eleven favourites
     * would be answering a question nobody asked.
     */
    private fun openFeed() {
        startActivity(ShortsActivity.intent(requireContext(), feedFilter()))
    }

    /** The same feed, starting on the clip that was tapped. */
    private fun openFeedAt(video: Video) {
        startActivity(ShortsActivity.intentAt(requireContext(), video.id, feedFilter()))
    }

    /** Folder mode has no chips, so it can only ever mean everything in those folders. */
    private fun feedFilter(): ShortsFilter =
        if (wholeDevice) prefs.shortsFilter else ShortsFilter.ALL

    // ---- presentation ----

    /**
     * Swaps the tab between its two shapes.
     *
     * The adapter is set here rather than once in [onCreateView] because the two modes put
     * genuinely different things in the same list: folders with checkboxes, or clips.
     */
    private fun applySourceMode() {
        val b = binding ?: return
        b.searchFolders.isVisible = !wholeDevice
        b.sourcesHeader.visibility = if (wholeDevice) View.GONE else View.VISIBLE
        b.footer.visibility = if (wholeDevice) View.GONE else View.VISIBLE
        b.toolbarActions.visibility = if (wholeDevice) View.VISIBLE else View.GONE
        // The chips narrow a list of clips; folder mode has a list of folders.
        b.filterBar.visibility = if (wholeDevice) View.VISIBLE else View.GONE
        if (wholeDevice) b.filters.check(chipFor(prefs.shortsFilter))

        if (wholeDevice) {
            showingFolders = false
            applyClipLayout()
        } else if (!showingFolders) {
            showingFolders = true
            appliedLayout = null
            b.list.layoutManager = LinearLayoutManager(requireContext())
            b.list.adapter = folderAdapter
        }
    }

    /**
     * Masonry, grid or list.
     *
     * Only the layout manager and the adapter change; the clips themselves are re-submitted
     * from what is already held. GAP_HANDLING_NONE matters more than it looks: the default
     * lets the staggered manager move an item to another column mid-scroll to close a gap,
     * which reads as the wall rearranging itself under your thumb.
     */
    private fun applyClipLayout() {
        val b = binding ?: return
        applyLayoutIcon()
        if (appliedLayout == prefs.shortsLayout) return
        appliedLayout = prefs.shortsLayout
        tileAdapter.layout = prefs.shortsLayout
        b.list.layoutManager = when (prefs.shortsLayout) {
            ShortsLayout.MASONRY -> StaggeredGridLayoutManager(
                COLUMNS,
                StaggeredGridLayoutManager.VERTICAL,
            ).apply { gapStrategy = StaggeredGridLayoutManager.GAP_HANDLING_NONE }

            ShortsLayout.GRID -> GridLayoutManager(requireContext(), COLUMNS)
            ShortsLayout.LIST -> LinearLayoutManager(requireContext())
        }
        b.list.adapter =
            if (prefs.shortsLayout == ShortsLayout.LIST) rowAdapter else tileAdapter
    }

    /** The toolbar button wears the layout you are in. */
    private fun applyLayoutIcon() {
        val b = binding ?: return
        b.btnViewOptions.setImageResource(
            when (prefs.shortsLayout) {
                ShortsLayout.MASONRY -> R.drawable.ic_view_masonry
                ShortsLayout.GRID -> R.drawable.ic_view_grid
                ShortsLayout.LIST -> R.drawable.ic_view_list
            }
        )
    }

    private fun showViewOptions() {
        // The sheet is built per opening, so it can be scoped to whichever quick view is
        // selected right now. In folder mode there are no quick views, and All is the scope
        // the folder list has always been sorted by.
        val scope = Prefs.shortsScope(if (wholeDevice) prefs.shortsFilter else ShortsFilter.ALL)
        ViewOptionsSheet(
            prefs = prefs,
            scope = scope,
            keys = SortLabels.VIDEO_KEYS,
            views = listOf(
                ViewChoice(
                    ShortsLayout.MASONRY.name,
                    R.string.view_masonry,
                    R.drawable.ic_view_masonry,
                ),
                ViewChoice(ShortsLayout.GRID.name, R.string.view_grid, R.drawable.ic_view_grid),
                ViewChoice(ShortsLayout.LIST.name, R.string.view_list, R.drawable.ic_view_list),
            ),
            getView = { prefs.shortsLayout.name },
            setView = { prefs.shortsLayout = ShortsLayout.from(it) },
            onViewChanged = {
                // Keep the reading position across a layout change where it means anything.
                val first = firstVisibleClip()
                applyClipLayout()
                showClips()
                if (first > 0) binding?.list?.scrollToPosition(first)
            },
            onSortChanged = { showClips() },
            // Only in whole-device mode: there is nothing to apply "everywhere" to when the
            // chips are not on screen.
            applyToAll = if (wholeDevice) Prefs.allShortsScopes() else emptyList(),
            applyToAllLabel = R.string.sort_apply_all_views,
            scopeLabel = if (wholeDevice) chipLabel(prefs.shortsFilter) else 0,
        ).show(requireContext())
    }

    /**
     * The topmost clip on screen, so switching layout leaves you looking at roughly what you
     * were looking at rather than back at the top of a thousand videos.
     */
    private fun firstVisibleClip(): Int {
        return when (val manager = binding?.list?.layoutManager) {
            is StaggeredGridLayoutManager ->
                manager.findFirstVisibleItemPositions(null).minOrNull() ?: 0

            is LinearLayoutManager -> manager.findFirstVisibleItemPosition()
            else -> 0
        }.coerceAtLeast(0)
    }

    // ---- loading ----

    private val refresh = GridRefresh()

    private fun load() {
        val b = binding ?: return
        refresh.load(requireContext(), { prefs.foldersExcludedFromFeed },
            display = { videos ->
                allVideos = videos
                if (!wholeDevice) {
                    folders = MediaLibrary.sortFolders(MediaLibrary.foldersOf(videos), prefs.sortFor(Prefs.SCOPE_LIBRARY))
                    folderAdapter.duplicateNames = folders.groupingBy { it.name }.eachCount()
                        .filterValues { it > 1 }.keys
                }
                showClips()
                updateCount()
            },
            loading = { busy ->
                b.loading.isVisible = busy
                if (busy) b.empty.isVisible = false
            },
            failed = { android.widget.Toast.makeText(b.root.context, R.string.grid_refresh_failed,
                android.widget.Toast.LENGTH_SHORT).show() },
        )
    }

    /** Fills the wall. Only whole-device mode has one. */
    private fun showClips() {
        val b = binding ?: return
        if (!wholeDevice) {
            b.empty.visibility = View.GONE
            return
        }
        clips = quickView(ShortsQuery.resolve(allVideos, prefs))
        tileAdapter.submit(clips)
        rowAdapter.submit(clips)

        val empty = clips.isEmpty()
        b.empty.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) applyEmptyText()
        b.count.text = getString(R.string.shorts_video_count, clips.size)
    }

    /**
     * The selected chip, applied.
     *
     * Membership comes from [ShortsQuery.narrow], which the feed calls too; only the order
     * is decided here. Recent narrows as well as orders — ordering alone would have made it
     * identical to All, whose default order is already newest first, and a chip that changes
     * nothing is worse than no chip at all.
     */
    private fun quickView(all: List<Video>): List<Video> {
        val filter = prefs.shortsFilter
        val kept = ShortsQuery.narrow(all, filter, prefs)
        // Each view's own order. Longest still starts longest-first and Recent newest-first —
        // that is their default, not a rule — and either can be re-sorted without dragging the
        // other three along, which is what sharing one setting used to do.
        return MediaLibrary.sortVideos(kept, prefs.sortFor(Prefs.shortsScope(filter)))
    }

    /** An empty wall means different things depending on which chip emptied it. */
    private fun applyEmptyText() {
        val b = binding ?: return
        when (prefs.shortsFilter) {
            ShortsFilter.FAVOURITES -> {
                b.emptyTitle.setText(R.string.shorts_empty_favourites_title)
                b.emptyBody.setText(R.string.shorts_empty_favourites_body)
            }

            ShortsFilter.RECENT -> {
                b.emptyTitle.setText(R.string.shorts_empty_recent_title)
                b.emptyBody.setText(R.string.shorts_empty_recent_body)
            }

            ShortsFilter.ALL, ShortsFilter.LONGEST -> {
                b.emptyTitle.setText(R.string.shorts_empty_title)
                b.emptyBody.setText(R.string.shorts_empty_body)
            }
        }
    }

    /** The quick view's own name, for the heading of the sheet that sorts it. */
    private fun chipLabel(filter: ShortsFilter): Int = when (filter) {
        ShortsFilter.ALL -> R.string.filter_all
        ShortsFilter.RECENT -> R.string.filter_recent
        ShortsFilter.FAVOURITES -> R.string.filter_favourites
        ShortsFilter.LONGEST -> R.string.filter_longest
    }

    private fun chipFor(filter: ShortsFilter): Int = when (filter) {
        ShortsFilter.ALL -> R.id.chip_all
        ShortsFilter.RECENT -> R.id.chip_recent
        ShortsFilter.FAVOURITES -> R.id.chip_favourites
        ShortsFilter.LONGEST -> R.id.chip_longest
    }

    private fun filterFor(chipId: Int): ShortsFilter = when (chipId) {
        R.id.chip_recent -> ShortsFilter.RECENT
        R.id.chip_favourites -> ShortsFilter.FAVOURITES
        R.id.chip_longest -> ShortsFilter.LONGEST
        else -> ShortsFilter.ALL
    }

    /** Keep the last folder above the entire footer, including the navigation capsule. */
    private fun setupFolders(b: FragmentShortsBinding) {
        b.footer.applyFloatingNavInset()
        val base = b.list.paddingBottom
        val gap = (8 * resources.displayMetrics.density).roundToInt()
        // Includes both the system inset and the capsule reserve. Never add these twice.
        b.footer.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val padding = base + bottom - top + gap
            if (b.list.paddingBottom != padding) b.list.updatePadding(bottom = padding)
        }
        val compact = resources.configuration.screenHeightDp < 480
        b.title.textSize = if (compact) 20f else 30f
        b.title.typeface = android.graphics.Typeface.DEFAULT_BOLD
        b.count.setText(R.string.shorts_sources_title)
        b.count.isVisible = !compact
        b.header.setPaddingRelative(2 * gap, if (compact) 0 else gap, 2 * gap, 0)
        b.allFolders.setOnClickListener { onlySelected = false; filterFolders(true) }
        b.selectedFolders.setOnClickListener { onlySelected = true; filterFolders(true) }
        b.searchFolders.setOnClickListener {
            b.query.isVisible = !b.query.isVisible
            val ime = androidx.core.view.WindowCompat.getInsetsController(requireActivity().window, b.query)
            if (b.query.isVisible) {
                b.query.requestFocus()
                ime.show(WindowInsetsCompat.Type.ime())
            } else {
                ime.hide(WindowInsetsCompat.Type.ime())
                b.query.text.clear()
            }
        }
        b.query.doAfterTextChanged { filterFolders(true) }
        filterFolders(false)
    }

    private fun filterFolders(reset: Boolean) {
        val b = binding ?: return
        val selected = prefs.shortsFolders
        val query = b.query.text.toString().trim()
        val visible = folders.filter {
            (!onlySelected || it.path in selected) &&
                (it.name.contains(query, true) || it.path.contains(query, true))
        }
        folderAdapter.submit(visible, selected)
        if (reset) b.list.scrollToPosition(0)
        b.allFolders.text = getString(R.string.folder_all_count, folders.size)
        b.selectedFolders.text = getString(R.string.folder_selected_count, folders.count { it.path in selected })
        listOf(b.allFolders, b.selectedFolders).forEach { tab ->
            val active = (tab === b.selectedFolders) == onlySelected
            tab.isSelected = active
            tab.alpha = if (active) 1f else 0.72f
            tab.setBackgroundResource(if (active) R.drawable.segment_on else 0)
            tab.typeface = if (active) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        b.empty.isVisible = !b.loading.isVisible && visible.isEmpty()
        b.emptyTitle.setText(if (onlySelected && query.isEmpty()) R.string.folder_select_hint else R.string.folder_no_matches)
        b.emptyBody.isVisible = false
    }

    private fun updateCount(animate: Boolean = false) {
        val b = binding ?: return
        if (wholeDevice) return
        filterFolders(false)
        val total = ShortsQuery.resolve(allVideos, prefs).size
        val show = total > 0
        b.videoTotal.text = total.toString()
        b.play.contentDescription = getString(R.string.shorts_play) + ", " +
            resources.getQuantityString(R.plurals.clip_total, total, total)
        val wasVisible = b.play.visibility == View.VISIBLE && b.play.isEnabled
        b.play.animate().cancel()
        b.play.isEnabled = show
        // A new container can already be enabled while still invisible. Always bind both.
        if (!animate || wasVisible == show || !b.play.isLaidOut) {
            b.play.visibility = if (show) View.VISIBLE else View.INVISIBLE
            b.play.alpha = if (show) 1f else 0f
            b.play.translationY = 0f
            b.play.scaleX = 1f
            b.play.scaleY = 1f
            return
        }
        val offset = 8f * resources.displayMetrics.density
        if (show) {
            b.play.visibility = View.VISIBLE
            b.play.alpha = 0f
            b.play.translationY = offset
            b.play.scaleX = .96f
            b.play.scaleY = .96f
        }
        val scale = if (show) 1f else .96f
        b.play.animate().alpha(if (show) 1f else 0f).translationY(if (show) 0f else offset)
            .scaleX(scale).scaleY(scale).setDuration(if (show) 290L else 155L)
            .setInterpolator(if (show) android.view.animation.OvershootInterpolator(1.15f)
                else android.view.animation.DecelerateInterpolator())
            .withEndAction { if (!b.play.isEnabled) b.play.visibility = View.INVISIBLE }.start()
    }

    override fun onDestroyView() {
        refresh.cancel()
        appliedLayout = null
        showingFolders = false
        binding?.play?.animate()?.cancel()
        binding?.list?.adapter = null
        binding = null
        super.onDestroyView()
    }

    private companion object {
        /**
         * Two columns, not three.
         *
         * Three was dense enough that a frame stopped being recognisable, which defeats the
         * point of a wall you are meant to choose from by looking. Two also gives masonry
         * room to be masonry: at three columns the height differences are too small to read
         * as anything but ragged.
         */
        const val COLUMNS = 2
    }
}

/** One navigation style's answer for a quick-view chip, checked and unchecked. */
private class ChipLook(
    val fillOn: Int,
    val fillOff: Int,
    val textOn: Int,
    val textOff: Int,
    val strokeOn: Int,
    val strokeOff: Int,
    val strokeWidth: Float,
)

/** The count under the title: secondary, but read rather than glanced at. */
private const val COUNT_ALPHA = 0.8f

/** How far the wall scrolls under the canopy before the canopy is at full strength. */
private const val CANOPY_SETTLE_DP = 72f

/** The shortcut capsule's corners: fully round at its 44dp height. */
private const val CAPSULE_RADIUS_DP = 22f
