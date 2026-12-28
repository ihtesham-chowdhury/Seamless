package com.seamless.player.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.format.Formatter
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.seamless.player.BuildConfig
import com.seamless.player.R
import com.seamless.player.SeamlessApp
import com.seamless.player.data.AccentColor
import com.seamless.player.data.NavStyle
import com.seamless.player.data.Prefs
import com.seamless.player.data.SettingsBackup
import com.seamless.player.data.ShortsSource
import com.seamless.player.data.ThemeMode
import com.seamless.player.data.subtitle.SubtitleStore
import com.seamless.player.databinding.DialogSubtitleAccountBinding
import com.seamless.player.databinding.DialogSubtitleKeyBinding
import com.seamless.player.pro.ProStore
import com.seamless.player.ui.MainActivity
import com.seamless.player.ui.about.AboutActivity
import com.seamless.player.ui.common.AccentColors
import com.seamless.player.ui.common.AppLock
import com.seamless.player.ui.common.ThemeManager
import com.seamless.player.ui.help.HelpActivity
import com.seamless.player.util.Background
import com.seamless.player.util.appVersionName
import com.seamless.player.util.applyFloatingNavInset

class SettingsFragment : PreferenceFragmentCompat() {

    private val prefs: Prefs by lazy { (requireActivity().application as SeamlessApp).prefs }

    /**
     * Where a backup goes, and where one comes from: the system's own file picker, both ways.
     *
     * Not the Google Drive API. That means Play Services, which is proprietary, and an app that
     * depends on nothing of the sort would stop being publishable on F-Droid for the sake of one
     * feature. The picker already offers Drive as a destination wherever Drive is installed,
     * along with every other provider on the device, so where a backup lives stays the user's
     * choice rather than this app's.
     *
     * Registered as properties because a launcher has to exist before the fragment starts.
     */
    private val exportBackup = registerForActivityResult(
        ActivityResultContracts.CreateDocument(SettingsBackup.MIME)
    ) { uri -> if (uri != null) writeBackup(uri) }

    private val importBackup = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) confirmRestore(uri) }

    /**
     * Wraps the preference list in a frame that carries a title, so this tab looks like the
     * other two. PreferenceFragmentCompat builds its own view and offers no way in.
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val list = super.onCreateView(inflater, container, savedInstanceState)
        val root = inflater.inflate(R.layout.fragment_settings, container, false) as LinearLayout
        root.addView(
            list,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // The cards are the separation now. A divider between two rows of the same card cuts
        // it in half, and one between two cards draws a line across the gap that separates
        // them.
        setDivider(null)
        setDividerHeight(0)
        listView.clipToPadding = false
        listView.applyFloatingNavInset()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        // Point the preference machinery at the same file Prefs writes to, so the two
        // never disagree about a value.
        preferenceManager.sharedPreferencesName = "settings"
        setPreferencesFromResource(R.xml.settings, rootKey)
        findPreference<Preference>("media_access")?.apply {
            isVisible = android.os.Build.VERSION.SDK_INT >= 31
            setOnPreferenceClickListener {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    val ctx = requireContext()
                    AlertDialog.Builder(ctx)
                        .setTitle("Media management access")
                        .setMessage("Android can allow Seamless to manage media without a separate system prompt for each deletion. Seamless will still ask you to confirm. You can revoke access here anytime.")
                        .setPositiveButton("Open settings") { _, _ ->
                            val request = Intent(android.provider.Settings.ACTION_REQUEST_MANAGE_MEDIA,
                                Uri.parse("package:" + ctx.packageName))
                            try {
                                startActivity(request)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(ctx, "Media management is unavailable on this device.", Toast.LENGTH_LONG).show()
                            }
                        }
                        .setNegativeButton(android.R.string.cancel, null).show()
                }
                true
            }
        }
        findPreference<Preference>("open_trash")?.apply {
            isVisible = android.os.Build.VERSION.SDK_INT >= 30
            setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), TrashActivity::class.java))
                true
            }
        }
        findPreference<Preference>("shorts_trash")?.isVisible = android.os.Build.VERSION.SDK_INT >= 30

        findPreference<ListPreference>("theme_mode")?.setOnPreferenceChangeListener { _, newValue ->
            // AppCompatDelegate recreates every live activity on its own once the mode
            // changes, so there is nothing else to do here.
            ThemeManager.applyNightMode(ThemeMode.from(newValue as String))
            true
        }

        findPreference<Preference>("accent_color")?.setOnPreferenceClickListener {
            showAccentPicker()
            true
        }
        updateAccentSummary()

        findPreference<Preference>("nav_style")?.setOnPreferenceClickListener {
            picker.showNavBars()
            true
        }

        findPreference<Preference>("seek_bar_style")?.setOnPreferenceClickListener {
            picker.showTimelines()
            true
        }

        wireProRow()
        updateStyleSummaries()

        wireResumeThreshold()

        findPreference<Preference>("help")?.setOnPreferenceClickListener {
            startActivity(HelpActivity.intent(requireContext()))
            true
        }

        findPreference<Preference>("reset_tips")?.setOnPreferenceClickListener {
            prefs.resetTips()
            toast(getString(R.string.settings_reset_tips_done))
            true
        }

        wireShortsSource()
        wireSubtitles()
        wireBackup()

        findPreference<Preference>("clear_resume")?.setOnPreferenceClickListener {
            prefs.clearAllPositions()
            toast(getString(R.string.settings_clear_resume_done))
            true
        }

        findPreference<Preference>("hidden_folders")?.setOnPreferenceClickListener {
            showHiddenFolders()
            true
        }
        updateHiddenSummary()

        // Refuse to arm a lock that cannot be opened again.
        findPreference<SwitchPreferenceCompat>("app_lock")?.setOnPreferenceChangeListener { pref, value ->
            if (value == true && !AppLock.isAvailable(requireActivity())) {
                toast(getString(R.string.lock_unavailable))
                (pref as SwitchPreferenceCompat).isChecked = false
                false
            } else {
                true
            }
        }

        findPreference<Preference>("locked_folders")?.setOnPreferenceClickListener {
            showLockedFolders()
            true
        }
        updateLockedSummary()

        findPreference<Preference>("version")?.apply {
            summary = getString(R.string.settings_about_summary, requireContext().appVersionName())
            setOnPreferenceClickListener {
                startActivity(AboutActivity.intent(requireContext()))
                true
            }
        }
    }

    /**
     * The resume threshold, mirrored from a String-valued preference into the Int the rest
     * of the app reads — the same split as the shorts length, for the same reason.
     *
     * The summary says what the number means rather than only repeating it, so this one does
     * not use the simple summary provider.
     */
    private fun wireResumeThreshold() {
        findPreference<ListPreference>("resume_minutes_label")?.apply {
            value = prefs.resumeThresholdMinutes.toString()
            summary = getString(R.string.settings_resume_summary, prefs.resumeThresholdMinutes)
            setOnPreferenceChangeListener { _, newValue ->
                val minutes = (newValue as String).toIntOrNull() ?: 10
                prefs.resumeThresholdMinutes = minutes
                summary = getString(R.string.settings_resume_summary, minutes)
                true
            }
        }
    }

    // ---- subtitles ----

    /**
     * The three rows that hold something rather than toggle something.
     *
     * All three write through [Prefs] rather than letting the preference machinery persist them:
     * the key and the password live in a separate file that is excluded from backup, and "clear"
     * is an action rather than a value.
     */
    private fun wireSubtitles() {
        findPreference<Preference>("subtitle_api_key")?.setOnPreferenceClickListener {
            showApiKeyDialog()
            true
        }
        findPreference<Preference>("subtitle_account")?.setOnPreferenceClickListener {
            showAccountDialog()
            true
        }
        findPreference<Preference>("subtitle_clear")?.setOnPreferenceClickListener {
            confirmClearSubtitles()
            true
        }
        updateSubtitleSummaries()
    }

    /**
     * Asks before deleting the lot.
     *
     * The row used to be called "Clear downloaded subtitles" and did exactly that on one tap,
     * with nothing to undo it. It is called "Downloaded subtitles" now — a thing you have,
     * with its size, sitting among the other settings — and the destructive half of it lives
     * where a destructive action belongs: behind a question that says what will go.
     */
    private fun confirmClearSubtitles() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_subtitle_clear_action)
            .setMessage(R.string.settings_subtitle_clear_confirm)
            .setPositiveButton(R.string.settings_subtitle_clear_action) { _, _ ->
                SubtitleStore(requireContext()).clear()
                toast(getString(R.string.settings_subtitle_clear_done))
                updateSubtitleSummaries()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateSubtitleSummaries() {
        findPreference<Preference>("subtitle_api_key")?.setSummary(
            if (prefs.subtitleApiKey.isBlank()) R.string.settings_subtitle_key_missing
            else R.string.settings_subtitle_key_present
        )

        findPreference<Preference>("subtitle_account")?.summary =
            prefs.subtitleAccountName.ifBlank {
                getString(R.string.settings_subtitle_account_none)
            }

        val store = SubtitleStore(requireContext())
        val held = store.count()
        findPreference<Preference>("subtitle_clear")?.summary = if (held == 0) {
            getString(R.string.settings_subtitle_clear_none)
        } else {
            resources.getQuantityString(
                R.plurals.settings_subtitle_clear_summary,
                held,
                held,
                Formatter.formatFileSize(requireContext(), store.totalBytes()),
            )
        }
    }

    private fun showApiKeyDialog() {
        val binding = DialogSubtitleKeyBinding.inflate(layoutInflater)
        binding.explain.text = linkedExplanation()
        binding.explain.movementMethod = LinkMovementMethod.getInstance()
        binding.key.setText(prefs.subtitleApiKey)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_subtitle_key_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val fresh = binding.key.text?.toString().orEmpty().trim()
                if (fresh != prefs.subtitleApiKey) {
                    // A different key is a different consumer, so the session token that came
                    // from the old one is worthless and would only produce a puzzling refusal.
                    prefs.subtitleToken = null
                }
                prefs.subtitleApiKey = fresh
                updateSubtitleSummaries()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * The explanation, with the registration address as a link.
     *
     * An address to read, remember and type into a browser is two steps too many for something
     * the dialog can simply open. Only the address is tappable, and it opens in the browser: the
     * page is fetched there, not by this app, so nothing about Seamless's networking changes.
     * If the address is ever missing from a translation, the text is shown as it is.
     */
    private fun linkedExplanation(): CharSequence {
        val message = getString(R.string.settings_subtitle_key_message)
        val address = getString(R.string.settings_subtitle_key_link)
        val start = message.indexOf(address)
        if (start < 0) return message
        return SpannableString(message).apply {
            setSpan(
                object : ClickableSpan() {
                    override fun onClick(widget: View) = openRegistration()
                },
                start,
                start + address.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
    }

    private fun openRegistration() {
        val page = Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.opensubtitles_consumers_url)))
        try {
            startActivity(page)
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.settings_link_no_browser))
        }
    }

    private fun showAccountDialog() {
        val binding = DialogSubtitleAccountBinding.inflate(layoutInflater)
        binding.username.setText(prefs.subtitleAccountName)
        binding.password.setText(prefs.subtitleAccountPassword)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_subtitle_account_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                prefs.subtitleAccountName = binding.username.text?.toString().orEmpty()
                prefs.subtitleAccountPassword = binding.password.text?.toString().orEmpty()
                // Signing in as somebody else, or out altogether, invalidates the old token.
                prefs.subtitleToken = null
                updateSubtitleSummaries()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- backup ----

    private fun wireBackup() {
        findPreference<Preference>("export_settings")?.setOnPreferenceClickListener {
            exportBackup.launch(SettingsBackup.suggestedName())
            true
        }
        findPreference<Preference>("import_settings")?.setOnPreferenceClickListener {
            // Anything, rather than only application/json: a file that has been round a cloud
            // drive and back often arrives claiming to be octet-stream, and refusing to show it
            // in the picker would be a puzzle. What is in it is checked when it is read.
            importBackup.launch(arrayOf("*/*"))
            true
        }
    }

    private fun writeBackup(uri: Uri) {
        val context = requireContext().applicationContext
        Background.run(
            work = {
                val text = SettingsBackup.write(context)
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("the file could not be opened for writing")
                stream.use { it.write(text.toByteArray()) }
            },
            then = { toast(getString(R.string.settings_backup_saved)) },
            onFailure = { toast(getString(R.string.settings_backup_failed)) },
        )
    }

    /** Restoring replaces what is here, so it is asked about first, in those words. */
    private fun confirmRestore(uri: Uri) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_restore_title)
            .setMessage(R.string.settings_restore_confirm)
            .setPositiveButton(R.string.settings_restore_action) { _, _ -> readBackup(uri) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun readBackup(uri: Uri) {
        val context = requireContext().applicationContext
        Background.run(
            work = {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("the file could not be opened")
                SettingsBackup.read(context, stream.use { it.readBytes().decodeToString() })
            },
            then = { restored ->
                toast(getString(R.string.settings_restore_done, restored))
                // Night mode is process-wide and an accent only applies while views inflate, so
                // the way to show restored appearance settings is to build the screen again.
                ThemeManager.applyNightMode(prefs.themeMode)
                activity?.recreate()
            },
            onFailure = { toast(getString(R.string.settings_restore_failed)) },
        )
    }

    private fun updateLockedSummary() {
        findPreference<Preference>("locked_folders")?.summary =
            getString(R.string.settings_locked_folders_summary, prefs.lockedFolders.size)
    }

    /** Lists what is locked; unlocking anything requires authenticating first. */
    private fun showLockedFolders() {
        val locked = prefs.lockedFolders.sorted()
        if (locked.isEmpty()) {
            toast(getString(R.string.no_locked_folders))
            return
        }
        val names = locked
            .map { path -> path.trimEnd('/').substringAfterLast('/').ifBlank { path } }
            .toTypedArray()

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_locked_folders_title)
            .setItems(names) { _, which ->
                AppLock.authenticate(requireActivity(), R.string.lock_remove_prompt_title, onSuccess = {
                    prefs.setFolderLocked(locked[which], false)
                    updateLockedSummary()
                })
            }
            .setNeutralButton(R.string.unlock_all) { _, _ ->
                AppLock.authenticate(requireActivity(), R.string.lock_remove_prompt_title, onSuccess = {
                    prefs.lockedFolders = emptySet()
                    updateLockedSummary()
                })
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateAccentSummary() {
        findPreference<Preference>("accent_color")?.summary =
            getString(AccentColors.label(prefs.accentColor))
    }

    /**
     * A grid of colour circles, the same idea as MX Player's accent picker. Unlike the
     * theme mode above, an accent change does not take effect on its own — a theme
     * overlay only applies while an activity's views are being inflated — so picking one
     * here recreates the activity.
     */
    private fun showAccentPicker() {
        val view = layoutInflater.inflate(R.layout.dialog_accent_picker, null)
        val grid = view.findViewById<GridLayout>(R.id.grid)
        val current = prefs.accentColor

        lateinit var dialog: AlertDialog

        AccentColor.entries.forEach { accent ->
            val item = layoutInflater.inflate(R.layout.item_accent_swatch, grid, false)
            val swatch = item.findViewById<View>(R.id.swatch)
            val check = item.findViewById<View>(R.id.check)

            val color = ContextCompat.getColor(requireContext(), AccentColors.previewColorRes(accent))
            (swatch.background.mutate() as GradientDrawable).setColor(color)
            check.visibility = if (accent == current) View.VISIBLE else View.GONE
            item.contentDescription = getString(AccentColors.label(accent))

            item.setOnClickListener {
                prefs.accentColor = accent
                dialog.dismiss()
                requireActivity().recreate()
            }
            grid.addView(item)
        }

        dialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_accent_title)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.show()
    }

    private fun updateHiddenSummary() {
        findPreference<Preference>("hidden_folders")?.summary =
            getString(R.string.settings_hidden_folders_summary, prefs.hiddenFolders.size)
    }

    /** Lists what is hidden; tapping an entry brings that folder back. */
    private fun showHiddenFolders() {
        val hidden = prefs.hiddenFolders.sorted()
        if (hidden.isEmpty()) {
            toast(getString(R.string.no_hidden_folders))
            return
        }
        val names = hidden
            .map { path -> path.trimEnd('/').substringAfterLast('/').ifBlank { path } }
            .toTypedArray()

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_hidden_folders_title)
            .setItems(names) { _, which ->
                prefs.unhideFolder(hidden[which])
                updateHiddenSummary()
            }
            .setNeutralButton(R.string.unhide_all) { _, _ ->
                prefs.hiddenFolders = emptySet()
                updateHiddenSummary()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * The shorts source, and the two filters that only mean anything in whole-device mode.
     *
     * The length cut-off needs mirroring by hand: its preference stores a String, because
     * that is all a ListPreference can store, while the rest of the app reads the setting as
     * an Int. Writing through to the real key here keeps one of them from surprising the
     * other later.
     */
    private fun wireShortsSource() {
        val landscape = findPreference<SwitchPreferenceCompat>("shorts_include_short_landscape")
        val length = findPreference<ListPreference>("shorts_max_landscape_label")

        fun applyEnabled() {
            val wholeDevice = prefs.shortsSource == ShortsSource.WHOLE_DEVICE
            landscape?.isEnabled = wholeDevice
            length?.isEnabled = wholeDevice && prefs.includeShortLandscape
        }

        findPreference<ListPreference>("shorts_source")?.apply {
            // The preference file may predate this screen, in which case the stored value is
            // whatever the old Shorts tab last wrote — or nothing at all.
            value = prefs.shortsSource.name
            setOnPreferenceChangeListener { _, _ ->
                // The stored value updates before this returns true, so read it afterwards.
                view?.post { applyEnabled() }
                true
            }
        }

        landscape?.setOnPreferenceChangeListener { _, _ ->
            view?.post { applyEnabled() }
            true
        }

        length?.apply {
            value = prefs.maxLandscapeSeconds.toString()
            setOnPreferenceChangeListener { _, newValue ->
                prefs.maxLandscapeSeconds = (newValue as String).toIntOrNull() ?: 30
                true
            }
        }

        applyEnabled()
    }

    // ---- the one-time unlock ----

    /**
     * The two style pickers, and what happens when one closes.
     *
     * A navigation bar changes under this very screen rather than after a restart, because the
     * capsule is right there: the choice is made by looking at it.
     */
    private val picker by lazy {
        StylePicker(
            context = requireContext(),
            inflater = layoutInflater,
            prefs = prefs,
            onLocked = { showProOffer() },
            onChosen = {
                (activity as? MainActivity)?.applyNavStyle(prefs.appliedNavStyle)
                updateStyleSummaries()
            },
        )
    }

    /** The shop. Only the Play build has one; released with this screen. */
    private var store: ProStore? = null

    private fun wireProRow() {
        val row = findPreference<Preference>("pro") ?: return
        if (!BuildConfig.PAID_FEATURES) {
            // Nothing is for sale in this build, and nothing in it is locked either.
            row.isVisible = false
            return
        }
        store = ProStore.of(requireContext())
        row.setOnPreferenceClickListener {
            showProOffer()
            true
        }
        updateProRow()
    }

    private fun showProOffer() {
        ProDialog.show(requireActivity(), layoutInflater, prefs, store) {
            toast(getString(R.string.pro_unlocked_done))
            updateProRow()
            updateStyleSummaries()
            (activity as? MainActivity)?.applyNavStyle(prefs.appliedNavStyle)
        }
    }

    private fun updateProRow() {
        val row = findPreference<Preference>("pro") ?: return
        val unlocked = prefs.proUnlocked
        row.setSummary(
            if (unlocked) R.string.settings_pro_summary_unlocked
            else R.string.settings_pro_summary_locked
        )
        // Bought and done: the row stays as a receipt rather than as a button to press again.
        row.isSelectable = !unlocked
    }

    /**
     * Both style rows say what is in effect, which is not always what is stored: a paid style
     * chosen before the unlock stays chosen, and the free default is what gets drawn.
     */
    private fun updateStyleSummaries() {
        findPreference<Preference>("nav_style")
            ?.setSummary(StylePicker.navLabel(prefs.appliedNavStyle))
        findPreference<Preference>("seek_bar_style")
            ?.setSummary(StylePicker.timelineLabel(prefs.appliedSeekBarStyle))
    }

    override fun onResume() {
        super.onResume()
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            findPreference<Preference>("media_access")?.summary =
                if (android.provider.MediaStore.canManageMedia(requireContext())) "Allowed · Seamless confirms deletions"
                else "Allow once to skip repeated Android delete prompts"
        }
        // Play may have granted this somewhere else since the screen was last open: another
        // phone, the Play website, or a purchase that was still pending. A null answer means
        // Play could not be asked, which is not the same as "not bought".
        store?.refresh { owned ->
            if (owned != null && owned != prefs.proUnlocked && isAdded) {
                prefs.proUnlocked = owned
                updateProRow()
                updateStyleSummaries()
                (activity as? MainActivity)?.applyNavStyle(prefs.appliedNavStyle)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        store?.release()
        store = null
    }

    private fun toast(text: String) =
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
}
