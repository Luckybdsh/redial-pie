package com.example.piecontrols

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.DragEvent
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Collections

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var homeScroll: ScrollView
    private lateinit var settingsScroll: ScrollView
    private lateinit var dragContainer: LinearLayout
    private lateinit var overlayCard: LinearLayout
    private lateinit var accessibilityCard: LinearLayout
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var selectedAppLabel: TextView
    private lateinit var homeNavTab: LinearLayout
    private lateinit var settingsNavTab: LinearLayout
    private lateinit var homeNavIcon: TextView
    private lateinit var homeNavText: TextView
    private lateinit var settingsNavIcon: TextView
    private lateinit var settingsNavText: TextView
    private lateinit var heroStatusChip: TextView
    private val themeCards = mutableMapOf<String, LinearLayout>()
    private val currentTiles = mutableListOf<TileData>()
    private var batteryCard: View? = null

    private val allActions = mapOf(
        0 to "Home", 1 to "Screenshot", 2 to "Back",
        3 to "Volume", 4 to "Recents", 5 to "Notifications", 6 to "Open App"
    )

    private data class TileData(val id: Int, val name: String)

    // Neubrutalism Design System Palette
    private object Neo {
        const val BACKGROUND = "#FFF8E7"   // Warm cream canvas
        const val PAPER = "#F4F4F0"        // Subtle off-white secondary surface
        const val SURFACE = "#FFFFFF"      // Default card surface
        const val INK = "#111111"          // Thick border / hard shadow / primary text
        const val MUTED = "#333333"        // High-contrast secondary text
        const val YELLOW = "#FFD84D"       // Hero card / active tab / highlight
        const val PINK = "#FF6B9D"         // Primary action accent
        const val GREEN = "#4ADE80"        // Success / granted status
        const val BLUE = "#60A5FA"         // Secondary active accent
        const val PURPLE = "#A78BFA"       // Soft brutalist purple
        const val ERROR = "#FF5A5F"        // Crisp brutalist alert red
    }

    private fun toggleTheme() {
        val next = !prefs.getBoolean("PREF_DARK_THEME", false)
        prefs.edit().putBoolean("PREF_DARK_THEME", next).apply()
        Toast.makeText(
            this,
            "Flowspace uses the high-contrast Neubrutalism palette",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun color(value: String) = Color.parseColor(value)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun dpF(value: Float) = value * resources.displayMetrics.density

    private fun flatBox(
        fill: String,
        stroke: String = Neo.INK,
        strokeDp: Float = 2.5f,
        radiusDp: Float = 10f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color(fill))
        setStroke(dpF(strokeDp).toInt(), color(stroke))
        cornerRadius = dpF(radiusDp)
    }

    /** Crisp solid offset shadow (no blur) using LayerDrawable. */
    private fun neoBox(
        fill: String,
        shadowDp: Int = 4,
        strokeDp: Float = 2.5f,
        radiusDp: Float = 10f,
        stroke: String = Neo.INK
    ): LayerDrawable {
        val offset = dp(shadowDp)
        val shadow = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color(Neo.INK))
            cornerRadius = dpF(radiusDp)
        }
        val face = flatBox(fill, stroke, strokeDp, radiusDp)
        return LayerDrawable(arrayOf(shadow, face)).apply {
            setLayerInset(0, offset, offset, 0, 0)
            setLayerInset(1, 0, 0, offset, offset)
        }
    }

    /** Clicky press animation: translates down-right into its hard shadow. */
    private fun View.attachNeoPress(shiftDp: Float = 3f) {
        val shift = dpF(shiftDp)
        setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().translationX(shift).translationY(shift).setDuration(60).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().translationX(0f).translationY(0f).setDuration(80).start()
                }
            }
            false // Keep click/long-click listeners working
        }
    }

    private fun text(
        value: String,
        size: Float,
        tint: String = Neo.INK,
        bold: Boolean = false,
        allCaps: Boolean = false,
        letterSpace: Float = 0f,
        tabular: Boolean = false
    ) = TextView(this).apply {
        text = if (allCaps) value.uppercase() else value
        textSize = size
        setTextColor(color(tint))
        typeface = Typeface.create(
            "sans-serif",
            if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        if (letterSpace != 0f) letterSpacing = letterSpace
        if (tabular) fontFeatureSettings = "tnum"
        setLineSpacing(dpF(2f), 1.05f)
    }

    private fun card(
        padding: Int = 16,
        fill: String = Neo.SURFACE,
        shadowDp: Int = 4,
        radiusDp: Float = 10f
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(padding), dp(padding), dp(padding) + dp(shadowDp), dp(padding) + dp(shadowDp))
        background = neoBox(fill, shadowDp = shadowDp, radiusDp = radiusDp)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) }
    }

    private fun section(title: String, subtitle: String = ""): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(14), dp(2), dp(10))
            addView(
                text(title, 12f, Neo.INK, bold = true, allCaps = true, letterSpace = 0.08f),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            if (subtitle.isNotBlank()) {
                addView(
                    text(subtitle, 10f, Neo.INK, bold = true, allCaps = true, letterSpace = 0.05f).apply {
                        background = flatBox(Neo.YELLOW, strokeDp = 1.5f, radiusDp = 6f)
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                    }
                )
            }
        }

    private fun neoButton(
        label: String,
        fill: String = Neo.PINK,
        textColor: String = Neo.INK,
        action: () -> Unit
    ) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setTextColor(color(textColor))
        background = neoBox(fill, shadowDp = 3, strokeDp = 2.5f, radiusDp = 10f)
        minHeight = dp(52)
        stateListAnimator = null
        setPadding(dp(16), dp(12), dp(16) + dp(3), dp(12) + dp(3))
        attachNeoPress(3f)
        setOnClickListener { action() }
    }

    private fun neoSwitchTrack(activeColor: String): Drawable {
        val checked = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color(activeColor))
            setStroke(dpF(2.5f).toInt(), color(Neo.INK))
            cornerRadius = dpF(16f)
            setSize(dp(54), dp(30))
        }
        val unchecked = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color(Neo.PAPER))
            setStroke(dpF(2.5f).toInt(), color(Neo.INK))
            cornerRadius = dpF(16f)
            setSize(dp(54), dp(30))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_checked), checked)
            addState(intArrayOf(), unchecked)
        }
    }

    private fun neoSwitchThumb(): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color(Neo.INK))
        setSize(dp(22), dp(22))
    }

    private fun applyNeoSeekBarStyle(seekBar: SeekBar, fillColor: String = Neo.YELLOW) {
        val bgTrack = flatBox(Neo.SURFACE, Neo.INK, strokeDp = 2f, radiusDp = 6f)
        val progressFill = ClipDrawable(
            flatBox(fillColor, Neo.INK, strokeDp = 2f, radiusDp = 6f),
            Gravity.START,
            ClipDrawable.HORIZONTAL
        )
        seekBar.progressDrawable = LayerDrawable(arrayOf(bgTrack, progressFill)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        seekBar.thumb = flatBox(Neo.PINK, Neo.INK, strokeDp = 2.5f, radiusDp = 4f).apply {
            setSize(dp(22), dp(22))
        }
        seekBar.thumbOffset = dp(4)
        seekBar.splitTrack = false
        seekBar.setPadding(dp(8), dp(12), dp(8), dp(12))
    }

    private val backupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { performBackup(it) }
        }

    private val restoreLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { performRestore(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("PiePrefs", Context.MODE_PRIVATE)

        val root = FrameLayout(this).apply {
            setBackgroundColor(color(Neo.BACKGROUND))
            fitsSystemWindows = true
        }

        homeScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(16), dp(16), dp(16), dp(112))
        }
        val home = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        home.addView(createTopBar())
        home.addView(createTopControlPanel())
        batteryCard = createBatteryOptimizationCard()
        home.addView(batteryCard)
        home.addView(createHeroCard())
        home.addView(section("YOUR CONTROLS", "FLOWSPACE"))
        home.addView(createQuickActions())
        home.addView(section("APPEARANCE", "Choose a style"))
        home.addView(createThemeStylePanel())
        home.addView(section("CUSTOM APP SHORTCUT", "Tap to change"))
        home.addView(createAppSelectPanel())
        home.addView(section("BEHAVIOR & EXCLUSIONS"))
        home.addView(createAutoHideLandscapeCard())
        home.addView(createAppBlacklistCard())
        home.addView(section("EDGE BAR SETTINGS"))
        home.addView(createSlidersPanel())
        home.addView(section("RADIAL ACTION ORDER", "Long press to move"))
        home.addView(createDragDropPanel())
        home.addView(section("DEVELOPER", "Open source"))
        home.addView(createDeveloperProfileCard())
        homeScroll.addView(home)
        root.addView(homeScroll)

        settingsScroll = ScrollView(this).apply {
            visibility = View.GONE
            clipToPadding = false
            setPadding(dp(16), dp(16), dp(16), dp(112))
        }
        val settings = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        settings.addView(createTopTitle("Settings & backup", "Your layout stays on this device."))
        settings.addView(section("DATA MANAGEMENT", "Export or import"))
        settings.addView(createBackupRestorePanel())
        settings.addView(section("DEVELOPER", "Creator profile"))
        settings.addView(createDeveloperProfileCard())
        settingsScroll.addView(settings)
        root.addView(settingsScroll)

        root.addView(createBottomNavBar())

        setContentView(root)
        loadTiles()
        showTutorialIfNeeded(root)
    }

    override fun onResume() {
        super.onResume()
        if (::statusDot.isInitialized) refreshPermissionStates()
        refreshBatteryCard()
        if (::heroStatusChip.isInitialized) updateHeroStatusChip()
    }

    private fun updateHeroStatusChip() {
        val enabled = prefs.getBoolean("PREF_SERVICE_ENABLED", true)
        heroStatusChip.text = if (enabled) "ACTIVE" else "PAUSED"
        heroStatusChip.background = flatBox(
            if (enabled) Neo.GREEN else Neo.PAPER,
            strokeDp = 2f,
            radiusDp = 6f
        )
    }

    private fun showTutorialIfNeeded(root: FrameLayout) {
        val tutorialPrefs = getSharedPreferences("pie_prefs", Context.MODE_PRIVATE)
        if (tutorialPrefs.getBoolean("tutorial_done", false)) return

        val titles = listOf(
            "Welcome to Flowspace",
            "Grant Permissions",
            "Customize Your Style"
        )
        val emojis = listOf("◉", "⚿", "◈")
        val descriptions = listOf(
            "Navigate your phone faster with a bold, customizable pie menu right from the edge of your screen.",
            "Enable the Accessibility Service and Screen Overlay permission on the main screen to use it anywhere.",
            "Pick from Simple, Neon, or Glass styles, adjust trigger size, and swipe inward from the edge anytime."
        )

        var currentStep = 0

        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#CC111111"))
            setPadding(dp(20), dp(20), dp(20), dp(20))
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val tutorialCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(20), dp(20) + dp(5), dp(20) + dp(5))
            background = neoBox(Neo.BACKGROUND, shadowDp = 5, strokeDp = 3f, radiusDp = 12f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val stepBadge = text("", 11f, Neo.INK, bold = true, allCaps = true, letterSpace = 0.06f).apply {
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 6f)
        }

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val skipButton = text("SKIP", 12f, Neo.INK, bold = true, letterSpace = 0.06f).apply {
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = flatBox(Neo.SURFACE, strokeDp = 2f, radiusDp = 6f)
            setOnClickListener {
                tutorialPrefs.edit().putBoolean("tutorial_done", true).apply()
                root.removeView(overlay)
            }
        }

        topRow.addView(stepBadge)
        topRow.addView(spacer)
        topRow.addView(skipButton)
        tutorialCard.addView(topRow)

        val contentBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(24), 0, dp(20))
        }

        val emojiView = TextView(this).apply {
            textSize = 36f
            setTextColor(color(Neo.INK))
            gravity = Gravity.CENTER
            background = neoBox(Neo.PINK, shadowDp = 3, strokeDp = 2.5f, radiusDp = 12f)
            setPadding(0, 0, dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(76), dp(76)).apply {
                bottomMargin = dp(18)
            }
        }

        val titleView = text("", 22f, Neo.INK, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }

        val descView = text("", 14f, Neo.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(dp(6), 0, dp(6), 0)
        }

        contentBox.addView(emojiView)
        contentBox.addView(titleView)
        contentBox.addView(descView)
        tutorialCard.addView(contentBox)

        val dotsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(20))
        }
        tutorialCard.addView(dotsContainer)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val backButton = neoButton("Back", fill = Neo.SURFACE) { }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }

        val nextButton = neoButton("Next", fill = Neo.YELLOW) { }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f)
        }

        buttonRow.addView(backButton)
        buttonRow.addView(nextButton)
        tutorialCard.addView(buttonRow)
        overlay.addView(tutorialCard)

        fun updateUI(animate: Boolean = true) {
            if (animate) {
                contentBox.alpha = 0f
                contentBox.translationY = dpF(8f)
                contentBox.animate().alpha(1f).translationY(0f).setDuration(180).start()
            }
            stepBadge.text = "STEP ${currentStep + 1} OF ${titles.size}"
            emojiView.text = emojis[currentStep]
            titleView.text = titles[currentStep]
            descView.text = descriptions[currentStep]

            nextButton.text = if (currentStep == titles.lastIndex) "Get Started" else "Next"
            skipButton.visibility = if (currentStep == titles.lastIndex) View.INVISIBLE else View.VISIBLE
            backButton.visibility = if (currentStep == 0) View.GONE else View.VISIBLE

            dotsContainer.removeAllViews()
            for (i in titles.indices) {
                val isActive = i == currentStep
                val dot = View(this).apply {
                    val width = if (isActive) dp(26) else dp(10)
                    layoutParams = LinearLayout.LayoutParams(width, dp(10)).apply {
                        setMargins(dp(4), 0, dp(4), 0)
                    }
                    background = flatBox(
                        if (isActive) Neo.INK else Neo.SURFACE,
                        strokeDp = 1.5f,
                        radiusDp = 4f
                    )
                }
                dotsContainer.addView(dot)
            }
        }

        backButton.setOnClickListener {
            if (currentStep > 0) {
                currentStep--
                updateUI()
            }
        }

        nextButton.setOnClickListener {
            if (currentStep < titles.lastIndex) {
                currentStep++
                updateUI()
            } else {
                tutorialPrefs.edit().putBoolean("tutorial_done", true).apply()
                root.removeView(overlay)
            }
        }

        updateUI(animate = false)
        root.addView(overlay)

        tutorialCard.alpha = 0f
        tutorialCard.scaleX = 0.94f
        tutorialCard.scaleY = 0.94f
        tutorialCard.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
    }

    private fun refreshBatteryCard() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val isIgnoring = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(packageName)
        } else {
            true
        }
        batteryCard?.visibility = if (isIgnoring) View.GONE else View.VISIBLE
    }

    private fun createBatteryOptimizationCard(): View = card(fill = Neo.PURPLE).apply {
        addView(text("Battery Optimization", 16f, Neo.INK, bold = true))
        addView(
            text(
                "Allow unrestricted background use so Pie Controls doesn't stop working.",
                13f,
                Neo.INK
            ).apply { setPadding(0, dp(4), 0, dp(12)) }
        )
        val allowBtn = neoButton("Allow Background Running", fill = Neo.YELLOW) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        addView(allowBtn)
    }

    private fun createAutoHideLandscapeCard(): View = card().apply {
        val row = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val textCol = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            }
        }
        textCol.addView(text("Auto-hide in Landscape", 15f, Neo.INK, bold = true))
        textCol.addView(text("Disable edge trigger in full-screen games & videos", 12f, Neo.MUTED))

        val toggle = Switch(this@MainActivity).apply {
            isChecked = prefs.getBoolean("PREF_HIDE_LANDSCAPE", false)
            trackDrawable = neoSwitchTrack(Neo.GREEN)
            thumbDrawable = neoSwitchThumb()
            splitTrack = false
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("PREF_HIDE_LANDSCAPE", isChecked).apply()
            }
        }

        row.addView(textCol)
        row.addView(toggle)
        addView(row)
    }

    private fun createAppBlacklistCard(): View = card().apply {
        val savedSet = prefs.getStringSet("PREF_BLACKLIST_APPS", emptySet()) ?: emptySet()
        isClickable = true
        attachNeoPress(3f)

        val row = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val textCol = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = text("App Blacklist (Exclusions)", 15f, Neo.INK, bold = true)
        val countText = text("${savedSet.size} apps excluded — Tap to choose", 12f, Neo.MUTED).apply {
            setPadding(0, dp(3), 0, 0)
        }
        textCol.addView(title)
        textCol.addView(countText)

        val badge = text("${savedSet.size}", 13f, Neo.INK, bold = true, tabular = true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(34)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 8f)
        }
        row.addView(textCol)
        row.addView(badge)
        addView(row)

        setOnClickListener {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val apps = pm.queryIntentActivities(intent, 0)
                .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }

            val appNames = apps.map { it.first }.toTypedArray()
            val appPackages = apps.map { it.second }
            val currentExcluded = (prefs.getStringSet("PREF_BLACKLIST_APPS", emptySet()) ?: emptySet()).toMutableSet()
            val checkedItems = BooleanArray(apps.size) { i -> currentExcluded.contains(appPackages[i]) }

            AlertDialog.Builder(this@MainActivity)
                .setTitle("Exclude Apps")
                .setMultiChoiceItems(appNames, checkedItems) { _, which, isChecked ->
                    val pkg = appPackages[which]
                    if (isChecked) currentExcluded.add(pkg) else currentExcluded.remove(pkg)
                }
                .setPositiveButton("Save") { _, _ ->
                    prefs.edit().putStringSet("PREF_BLACKLIST_APPS", HashSet(currentExcluded)).apply()
                    countText.text = "${currentExcluded.size} apps excluded — Tap to choose"
                    badge.text = "${currentExcluded.size}"
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun createTopTitle(title: String, subtitle: String): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(6), dp(2), dp(14))
            addView(text(title, 28f, Neo.INK, bold = true, letterSpace = -0.02f))
            addView(text(subtitle, 14f, Neo.MUTED).apply { setPadding(0, dp(4), 0, 0) })
        }

    private fun createTopBar(): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(16))

            val mark = TextView(this@MainActivity).apply {
                text = "◉"
                textSize = 26f
                setTextColor(color(Neo.INK))
                gravity = Gravity.CENTER
                setPadding(0, 0, dp(3), dp(3))
                background = neoBox(Neo.YELLOW, shadowDp = 3, strokeDp = 2.5f, radiusDp = 10f)
                layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply {
                    marginEnd = dp(12)
                }
            }
            addView(mark)

            val titleBox = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(text("Flowspace", 25f, Neo.INK, bold = true, letterSpace = -0.02f))
                addView(text("Your personal action hub", 12f, Neo.MUTED))
            }
            addView(titleBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val settingsButton = TextView(this@MainActivity).apply {
                text = "⚙"
                textSize = 22f
                gravity = Gravity.CENTER
                setTextColor(color(Neo.INK))
                setPadding(0, 0, dp(3), dp(3))
                background = neoBox(Neo.SURFACE, shadowDp = 3, strokeDp = 2.5f, radiusDp = 10f)
                contentDescription = "Theme info"
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                isClickable = true
                attachNeoPress(2.5f)
                setOnClickListener { toggleTheme() }
            }
            addView(settingsButton)
        }

    private fun createHeroCard(): View =
        card(padding = 18, fill = Neo.YELLOW, shadowDp = 4, radiusDp = 12f).apply {
            addView(
                text("TACTILE MOMENTUM", 11f, Neo.INK, bold = true, allCaps = true, letterSpace = 0.1f)
            )
            addView(
                text("Your controls,\nin your flow.", 28f, Neo.INK, bold = true, letterSpace = -0.02f).apply {
                    setPadding(0, dp(8), 0, dp(8))
                }
            )
            addView(
                text(
                    "Manage your edge bar, choose a visual style, and arrange the actions you use most.",
                    14f, Neo.INK
                )
            )

            // Crisp black divider
            addView(View(this@MainActivity).apply {
                setBackgroundColor(color(Neo.INK))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(2)
                ).apply { topMargin = dp(16); bottomMargin = dp(12) }
            })

            val footerRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                addView(
                    text("RADIAL HUB", 11f, Neo.INK, bold = true, letterSpace = 0.06f).apply {
                        background = flatBox(Neo.SURFACE, strokeDp = 2f, radiusDp = 6f)
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                    }
                )
                addView(View(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
                heroStatusChip = text("", 11f, Neo.INK, bold = true, letterSpace = 0.06f).apply {
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                }
                updateHeroStatusChip()
                addView(heroStatusChip)
            }
            addView(footerRow)
        }

    private fun createQuickActions(): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val rows = listOf(
                arrayOf("◉", "Edge bar & permissions", "Toggle the service and manage access", Neo.PINK),
                arrayOf("◈", "Visual style", "Simple, Neon or Glass appearance", Neo.BLUE),
                arrayOf("☷", "Action order", "Long-press a tile to move it", Neo.PURPLE)
            )
            rows.forEach { (icon, title, desc, badgeColor) ->
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(12), dp(12) + dp(3), dp(12) + dp(3))
                    background = neoBox(Neo.SURFACE, shadowDp = 3, radiusDp = 10f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10) }

                    val iconView = TextView(this@MainActivity).apply {
                        text = icon
                        textSize = 20f
                        gravity = Gravity.CENTER
                        setTextColor(color(Neo.INK))
                        background = flatBox(badgeColor, strokeDp = 2f, radiusDp = 8f)
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                            marginEnd = dp(12)
                        }
                    }
                    addView(iconView)

                    val labels = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(text(title, 15f, Neo.INK, bold = true))
                        addView(text(desc, 12f, Neo.MUTED))
                    }
                    addView(labels)
                    addView(text("›", 22f, Neo.INK, bold = true).apply {
                        setPadding(dp(6), 0, dp(2), 0)
                    })
                }
                addView(row)
            }
        }

    private fun createBottomNavBar(): View =
        FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply { setMargins(dp(16), 0, dp(16), dp(14)) }

            val bar = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(8), dp(8), dp(8) + dp(4), dp(8) + dp(4))
                background = neoBox(Neo.SURFACE, shadowDp = 4, strokeDp = 2.5f, radiusDp = 12f)
            }
            homeNavTab = createNavTab("⌂", "Hub", true) { switchTab(true) }
            homeNavIcon = homeNavTab.getChildAt(0) as TextView
            homeNavText = homeNavTab.getChildAt(1) as TextView
            settingsNavTab = createNavTab("⚙", "Setup", false) { switchTab(false) }
            settingsNavIcon = settingsNavTab.getChildAt(0) as TextView
            settingsNavText = settingsNavTab.getChildAt(1) as TextView
            bar.addView(homeNavTab)
            bar.addView(settingsNavTab)
            addView(bar)
        }

    private fun createNavTab(icon: String, title: String, active: Boolean, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
            background = if (active) flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 8f) else null
            val iconView = text(icon, 18f, Neo.INK, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, dp(6), 0)
            }
            val titleView = text(title, 13f, Neo.INK, bold = true).apply {
                gravity = Gravity.CENTER
            }
            addView(iconView)
            addView(titleView)
            isClickable = true
            setOnClickListener { action() }
        }

    private fun switchTab(isHome: Boolean) {
        homeScroll.visibility = if (isHome) View.VISIBLE else View.GONE
        settingsScroll.visibility = if (isHome) View.GONE else View.VISIBLE
        homeNavTab.background = if (isHome) flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 8f) else null
        settingsNavTab.background = if (!isHome) flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 8f) else null
        homeNavIcon.setTextColor(color(Neo.INK))
        homeNavText.setTextColor(color(Neo.INK))
        settingsNavIcon.setTextColor(color(Neo.INK))
        settingsNavText.setTextColor(color(Neo.INK))
    }

    private fun createTopControlPanel(): View {
        val panel = card(16)
        val switchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text("Radial controls", 18f, Neo.INK, bold = true))
            addView(text("Quick toggle edge bar on or off", 12f, Neo.MUTED))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            }
        }
        val masterSwitch = SwitchCompat(this).apply {
            isChecked = prefs.getBoolean("PREF_SERVICE_ENABLED", true)
            trackDrawable = neoSwitchTrack(Neo.GREEN)
            thumbDrawable = neoSwitchThumb()
            splitTrack = false
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("PREF_SERVICE_ENABLED", checked).apply()
                if (::heroStatusChip.isInitialized) updateHeroStatusChip()
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Controls enabled in preferences" else "Controls paused in preferences",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        switchRow.addView(titleLayout)
        switchRow.addView(masterSwitch)
        panel.addView(switchRow)

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(12))
        }
        statusDot = View(this).apply {
            background = flatBox(Neo.ERROR, strokeDp = 1.5f, radiusDp = 10f)
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(8) }
        }
        statusText = text("CHECKING PERMISSIONS", 11f, Neo.INK, bold = true, letterSpace = 0.06f)
        statusRow.addView(statusDot)
        statusRow.addView(statusText)
        panel.addView(statusRow)

        val permissionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        overlayCard = permissionBox("Screen overlay").apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            attachNeoPress(2.5f)
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        }
        accessibilityCard = permissionBox("Accessibility").apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
            attachNeoPress(2.5f)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        permissionRow.addView(overlayCard)
        permissionRow.addView(accessibilityCard)
        panel.addView(permissionRow)
        return panel
    }

    private fun permissionBox(title: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(12), dp(12) + dp(3), dp(12) + dp(3))
        background = neoBox(Neo.PAPER, shadowDp = 3, radiusDp = 8f)
        isClickable = true
        addView(text(title, 13f, Neo.INK, bold = true))
        addView(text("Tap to manage", 11f, Neo.MUTED).apply { setPadding(0, dp(2), 0, 0) })
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val fullName = "$packageName/${PieAccessibilityService::class.java.name}"
        val shortName = "$packageName/.${PieAccessibilityService::class.java.simpleName}"
        return enabledServices.split(":").any {
            it.equals(fullName, ignoreCase = true) || it.equals(shortName, ignoreCase = true)
        }
    }

    private fun refreshPermissionStates() {
        if (!::statusDot.isInitialized) return
        val overlayGranted = Settings.canDrawOverlays(this)
        val accessibilityGranted = isAccessibilityEnabled()
        val allGranted = overlayGranted && accessibilityGranted

        statusDot.background = flatBox(
            if (allGranted) Neo.GREEN else Neo.ERROR,
            strokeDp = 1.5f,
            radiusDp = 10f
        )
        statusText.text = when {
            allGranted -> "ALL PERMISSIONS GRANTED"
            !overlayGranted && !accessibilityGranted -> "PERMISSIONS NEEDED"
            !overlayGranted -> "OVERLAY PERMISSION NEEDED"
            else -> "ACCESSIBILITY PERMISSION NEEDED"
        }
        statusText.setTextColor(color(Neo.INK))

        overlayCard.background = neoBox(
            if (overlayGranted) Neo.GREEN else Neo.PAPER,
            shadowDp = 3,
            radiusDp = 8f
        )
        accessibilityCard.background = neoBox(
            if (accessibilityGranted) Neo.GREEN else Neo.PAPER,
            shadowDp = 3,
            radiusDp = 8f
        )
    }

    private fun createThemeStylePanel(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val styles = listOf(
            Triple("Simple", "Flat colors", "Simple"),
            Triple("Neon", "Glowing hover", "Neon"),
            Triple("Glass", "Frosted blur", "Glass")
        )
        val selected = prefs.getString("PREF_VISUAL_STYLE", "Neon") ?: "Neon"
        styles.forEachIndexed { i, style ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(14), dp(12) + dp(3), dp(14) + dp(3))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = if (i == 0) 0 else dp(4)
                    marginEnd = if (i == styles.lastIndex) 0 else dp(4)
                }
                isClickable = true
                attachNeoPress(2.5f)
                addView(text(style.first, 14f, Neo.INK, bold = true))
                addView(text(style.second, 11f, Neo.MUTED).apply { setPadding(0, dp(2), 0, 0) })
                setOnClickListener {
                    prefs.edit().putString("PREF_VISUAL_STYLE", style.third).apply()
                    updateThemeSelectionUI(style.third)
                    Toast.makeText(
                        this@MainActivity,
                        "${style.first} style selected",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            themeCards[style.third] = item
            row.addView(item)
        }
        updateThemeSelectionUI(selected)
        return row
    }

    private fun updateThemeSelectionUI(selectedTheme: String) {
        val accentMap = mapOf(
            "Simple" to Neo.YELLOW,
            "Neon" to Neo.PINK,
            "Glass" to Neo.BLUE
        )
        themeCards.forEach { (name, item) ->
            val isSelected = name == selectedTheme
            item.background = neoBox(
                fill = if (isSelected) (accentMap[name] ?: Neo.YELLOW) else Neo.SURFACE,
                shadowDp = if (isSelected) 3 else 3,
                strokeDp = if (isSelected) 3f else 2.5f,
                radiusDp = 10f
            )
        }
    }

    private fun createAppSelectPanel(): View = card().apply {
        isClickable = true
        selectedAppLabel = text(
            "Selected app: ${prefs.getString("PREF_CUSTOM_APP_NAME", "YouTube")}",
            15f, Neo.INK, bold = true
        ).apply { setPadding(0, 0, 0, dp(12)) }
        addView(selectedAppLabel)
        addView(neoButton("Choose app", fill = Neo.YELLOW) { showAppPicker() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
    }

    private fun showAppPicker() {
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(intent, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .sortedBy { it.first }
        if (apps.isEmpty()) {
            Toast.makeText(this, "No launchable apps found", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Choose app")
            .setItems(apps.map { it.first }.toTypedArray()) { _, index ->
                val (name, packageName) = apps[index]
                prefs.edit().putString("PREF_CUSTOM_APP_NAME", name)
                    .putString("PREF_CUSTOM_APP_PKG", packageName).apply()
                selectedAppLabel.text = "Selected app: $name"
                Toast.makeText(this, "Saved. Reload the service to apply.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createSlidersPanel(): View {
        val panel = card()

        fun sliderRow(
            title: String,
            key: String,
            default: Int,
            max: Int,
            offset: Int = 0,
            fillColor: String = Neo.YELLOW
        ) {
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(2))
            }
            val label = text(title, 14f, Neo.INK, bold = true)
            val initialStored = prefs.getInt(key, default)
            val valueBadge = text("$initialStored", 12f, Neo.INK, bold = true, tabular = true).apply {
                background = flatBox(fillColor, strokeDp = 2f, radiusDp = 6f)
                setPadding(dp(8), dp(3), dp(8), dp(3))
            }
            header.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            header.addView(valueBadge)
            panel.addView(header)

            val slider = SeekBar(this).apply {
                this.max = max
                progress = (initialStored - offset).coerceIn(0, max)
                applyNeoSeekBarStyle(this, fillColor)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                        val stored = value + offset
                        valueBadge.text = "$stored"
                        if (fromUser) prefs.edit().putInt(key, stored).apply()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            panel.addView(
                slider,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            )
        }

        sliderRow("Bar height", "PREF_BAR_HEIGHT", 750, 1200, 200, Neo.YELLOW)
        sliderRow("Bar width", "PREF_BAR_WIDTH", 55, 80, 20, Neo.BLUE)
        sliderRow("Bar opacity (%)", "PREF_BAR_ALPHA", 100, 100, 0, Neo.GREEN)

        // Vertical position slider (-500..500)
        val posHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(2))
        }
        val initialPos = prefs.getInt("PREF_BAR_POS", 0)
        val posBadge = text("$initialPos", 12f, Neo.INK, bold = true, tabular = true).apply {
            background = flatBox(Neo.PURPLE, strokeDp = 2f, radiusDp = 6f)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        posHeader.addView(
            text("Vertical position", 14f, Neo.INK, bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        posHeader.addView(posBadge)
        panel.addView(posHeader)

        val pos = SeekBar(this).apply {
            max = 1000
            progress = (initialPos + 500).coerceIn(0, 1000)
            applyNeoSeekBarStyle(this, Neo.PURPLE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    val stored = value - 500
                    posBadge.text = "$stored"
                    if (fromUser) prefs.edit().putInt("PREF_BAR_POS", stored).apply()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        panel.addView(pos)
        return panel
    }

    private fun createDragDropPanel(): View {
        dragContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(4))
        }
        return dragContainer
    }

    private fun loadTiles() {
        val saved = prefs.getString("PREF_TILE_ACTIONS", "2,0,6,4,1") ?: "2,0,6,4,1"
        currentTiles.clear()
        saved.split(",").mapNotNull { it.toIntOrNull() }.forEach { id ->
            currentTiles.add(TileData(id, allActions[id] ?: "Unknown"))
        }
        renderTiles()
    }

    private fun renderTiles() {
        dragContainer.removeAllViews()
        currentTiles.forEachIndexed { index, tile ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(14) + dp(3), dp(12) + dp(3))
                background = neoBox(Neo.SURFACE, shadowDp = 3, radiusDp = 10f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4), 0, dp(6)) }
                tag = index

                addView(text("⠿", 22f, Neo.INK, bold = true).apply {
                    gravity = Gravity.CENTER
                    background = flatBox(Neo.YELLOW, strokeDp = 2f, radiusDp = 6f)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(12) }
                })
                addView(
                    text(tile.name, 15f, Neo.INK, bold = true),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(text("${index + 1}", 11f, Neo.INK, bold = true, tabular = true).apply {
                    background = flatBox(Neo.PAPER, strokeDp = 1.5f, radiusDp = 6f)
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                })
            }
            row.setOnLongClickListener { view ->
                val data = ClipData(
                    view.tag.toString(),
                    arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                    ClipData.Item(index.toString())
                )
                view.startDragAndDrop(data, View.DragShadowBuilder(view), null, 0)
                true
            }
            row.setOnDragListener { view, event ->
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DRAG_ENTERED -> {
                        view.background = neoBox(Neo.PINK, shadowDp = 3, radiusDp = 10f)
                        true
                    }
                    DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> {
                        view.background = neoBox(Neo.SURFACE, shadowDp = 3, radiusDp = 10f)
                        true
                    }
                    DragEvent.ACTION_DROP -> {
                        val from = event.clipData.getItemAt(0).text.toString().toIntOrNull()
                        val to = view.tag as? Int
                        if (from != null && to != null && from in currentTiles.indices && to in currentTiles.indices) {
                            Collections.swap(currentTiles, from, to)
                            saveTileOrder()
                            renderTiles()
                        }
                        true
                    }
                    else -> false
                }
            }
            dragContainer.addView(row)
        }
    }

    private fun saveTileOrder() {
        prefs.edit().putString(
            "PREF_TILE_ACTIONS", currentTiles.joinToString(",") { it.id.toString() }
        ).apply()
    }

    private fun createBackupRestorePanel(): View {
        val panel = card()
        panel.addView(
            text(
                "Create a copy of your settings or restore a previous file.",
                13f,
                Neo.MUTED
            ).apply { setPadding(0, 0, 0, dp(14)) }
        )

        val backupBtn = neoButton("Create backup", fill = Neo.PINK) {
            backupLauncher.launch("pie_backup.json")
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val restoreBtn = neoButton("Restore backup", fill = Neo.SURFACE) {
            restoreLauncher.launch(arrayOf("application/json", "*/*"))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        panel.addView(backupBtn)
        panel.addView(restoreBtn)
        return panel
    }

    private fun performBackup(uri: Uri) {
        try {
            val json = JSONObject()
            prefs.all.forEach { (key, value) -> json.put(key, value) }
            contentResolver.openOutputStream(uri)?.use {
                it.write(json.toString(2).toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Could not open output file")
            Toast.makeText(this, "Backup saved successfully", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun performRestore(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input)).readText()
            } ?: throw IllegalStateException("Could not read file")
            val json = JSONObject(content)
            val editor = prefs.edit()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                when (val value = json.get(key)) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Double -> editor.putFloat(key, value.toFloat())
                    is String -> editor.putString(key, value)
                    JSONObject.NULL -> editor.remove(key)
                }
            }
            editor.apply()
            Toast.makeText(this, "Backup restored. Refreshing settings…", Toast.LENGTH_SHORT).show()
            recreate()
        } catch (e: Exception) {
            Toast.makeText(this, "Restore failed: invalid or unreadable file", Toast.LENGTH_LONG).show()
        }
    }

    private fun createDeveloperProfileCard(): View {
        val panel = card(16)

        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }

        val avatarContainer = FrameLayout(this).apply {
            val size = dp(64)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color(Neo.YELLOW))
                setStroke(dpF(3f).toInt(), color(Neo.INK))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }

        val avatarImage = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP

            val resId = resources.getIdentifier("profile", "drawable", packageName)
            if (resId != 0) setImageResource(resId)

            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
        }
        avatarContainer.addView(avatarImage)
        profileRow.addView(avatarContainer)

        val infoColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(
                text("DEVELOPER", 10f, Neo.INK, bold = true, letterSpace = 0.08f).apply {
                    background = flatBox(Neo.YELLOW, strokeDp = 1.5f, radiusDp = 4f)
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
            )
            addView(text("Luckybdsh", 20f, Neo.INK, bold = true).apply {
                setPadding(0, dp(4), 0, dp(2))
            })
            addView(text("Creator of Flowspace & Radial Controls", 12f, Neo.MUTED))
        }
        profileRow.addView(infoColumn)
        panel.addView(profileRow)

        val githubButton = neoButton("</>  GitHub", fill = Neo.YELLOW) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Luckybdsh"))
            startActivity(intent)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        panel.addView(githubButton)

        return panel
    }
}
