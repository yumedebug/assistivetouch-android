package io.github.yumedebug.assistivetouch

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/**
 * Settings screen. Dark theme, card sections, vector icons, no ads,
 * no tracking, no network. Everything is stored locally.
 */
class MainActivity : Activity() {

    private lateinit var overlayStatus: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var previewOrb: OrbView
    private lateinit var previewWrap: FrameLayout
    private val menuCheckBoxes = mutableMapOf<Action, CheckBox>()

    private val bg = Color.rgb(13, 15, 19)
    private val card = Color.rgb(24, 27, 34)
    private val cardStroke = Color.argb(36, 255, 255, 255)
    private val textPrimary = Color.rgb(242, 244, 248)
    private val textSecondary = Color.rgb(158, 168, 182)
    private val accent = Color.rgb(124, 196, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun text(
        value: String,
        size: Float = 15f,
        color: Int = textPrimary,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = false
    }

    private fun section(title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 22, cardStroke)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        box.addView(text(title, 16f, bold = true))
        return box
    }

    private fun spacer(heightDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(heightDp))
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.rgb(10, 18, 28))
            setTypeface(typeface, Typeface.BOLD)
            background = StateListDrawable().apply {
                addState(
                    intArrayOf(android.R.attr.state_pressed),
                    rounded(Color.rgb(88, 164, 230), 16)
                )
                addState(intArrayOf(), rounded(accent, 16))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
            ).apply { topMargin = dp(10) }
            setOnClickListener { onClick() }
        }

    private fun ghostButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(textPrimary)
            background = StateListDrawable().apply {
                addState(
                    intArrayOf(android.R.attr.state_pressed),
                    rounded(Color.argb(60, 255, 255, 255), 16)
                )
                addState(
                    intArrayOf(),
                    rounded(Color.argb(24, 255, 255, 255), 16, cardStroke)
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
            ).apply { topMargin = dp(10) }
            setOnClickListener { onClick() }
        }

    private fun statusRow(label: String): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        row.addView(text(label, 14f, textSecondary).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        })
        val chip = text("", 13f, bold = true).apply {
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        row.addView(chip)
        return row to chip
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(36))
            setBackgroundColor(bg)
        }

        // Header with a live preview of the orb.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        previewWrap = FrameLayout(this).apply {
            background = rounded(Color.rgb(31, 35, 44), 24, cardStroke)
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
        }
        previewOrb = OrbView(this)
        previewWrap.addView(previewOrb)
        updatePreview()
        header.addView(previewWrap)
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
        }
        titles.addView(text("AssistiveTouch", 25f, bold = true))
        titles.addView(spacer(6))
        titles.addView(
            text(
                "Ad-free, open source floating button.\n" +
                    "No tracking, no network, no data collection.",
                13.5f, textSecondary
            )
        )
        header.addView(titles)
        root.addView(header)

        // Setup
        val setup = section("Setup")
        val (overlayRow, overlayChip) = statusRow("Display over other apps")
        overlayStatus = overlayChip
        setup.addView(overlayRow)
        val (accessRow, accessChip) = statusRow("Accessibility service")
        accessibilityStatus = accessChip
        setup.addView(accessRow)
        setup.addView(primaryButton("Allow display over other apps") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        })
        setup.addView(ghostButton("Enable accessibility service") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(
                this,
                "Find AssistiveTouch in Installed apps and turn it on",
                Toast.LENGTH_LONG
            ).show()
        })
        val startStop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        startStop.addView(primaryButton("Start") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(
                    this,
                    "Allow display over other apps first",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                OverlayService.start(this)
                updateStatus()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
                .apply { topMargin = dp(10); rightMargin = dp(6) }
        })
        startStop.addView(ghostButton("Stop") {
            OverlayService.stop(this)
            updateStatus()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
                .apply { topMargin = dp(10); leftMargin = dp(6) }
        })
        setup.addView(startStop)
        root.addView(setup)

        // Button appearance
        val buttonSection = section("Button")
        val opacityLabel = text("", 14f, textSecondary)
        fun refreshOpacityLabel() {
            opacityLabel.text = "Opacity  ·  ${Prefs.opacity(this)}%"
        }
        refreshOpacityLabel()
        buttonSection.addView(spacer(12))
        buttonSection.addView(opacityLabel)
        buttonSection.addView(seekBar(20, 100, Prefs.opacity(this)) { value ->
            Prefs.setOpacity(this, value)
            refreshOpacityLabel()
            updatePreview()
            OverlayService.refresh(this)
        })
        val sizeLabel = text("", 14f, textSecondary)
        fun refreshSizeLabel() {
            sizeLabel.text = "Size  ·  ${Prefs.sizeDp(this)} dp"
        }
        refreshSizeLabel()
        buttonSection.addView(spacer(8))
        buttonSection.addView(sizeLabel)
        buttonSection.addView(seekBar(40, 80, Prefs.sizeDp(this)) { value ->
            Prefs.setSizeDp(this, value)
            refreshSizeLabel()
            updatePreview()
            OverlayService.refresh(this)
        })
        buttonSection.addView(spacer(4))
        buttonSection.addView(
            text(
                "Drag to move. It snaps to the nearest edge and " +
                    "fades a little when idle.",
                13f, textSecondary
            )
        )
        root.addView(buttonSection)

        // Tap actions
        val tapSection = section("Tap actions")
        fun tapRow(label: String, spinner: Spinner) {
            tapSection.addView(spacer(12))
            tapSection.addView(text(label, 14f, textSecondary))
            tapSection.addView(spacer(6))
            tapSection.addView(spinner)
        }
        tapRow("Single tap", actionSpinner(Prefs.tapAction(this)) {
            Prefs.setTapAction(this, it)
        })
        tapRow("Double tap", actionSpinner(Prefs.doubleTapAction(this)) {
            Prefs.setDoubleTapAction(this, it)
        })
        tapRow("Long press", actionSpinner(Prefs.longPressAction(this)) {
            Prefs.setLongPressAction(this, it)
        })
        root.addView(tapSection)

        // Menu items
        val menuSection = section("Menu items")
        menuSection.addView(spacer(6))
        menuSection.addView(
            text("Choose what appears in the menu", 13.5f, textSecondary)
        )
        val enabled = Prefs.menuItems(this).toSet()
        for (action in Action.DEFAULT_MENU) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
            }
            val disc = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(34, 255, 255, 255))
                }
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            }
            disc.addView(ImageView(this).apply {
                setImageResource(iconFor(action))
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20)).apply {
                    gravity = Gravity.CENTER
                }
            })
            row.addView(disc)
            val checkBox = CheckBox(this).apply {
                text = action.label
                textSize = 15f
                setTextColor(textPrimary)
                isChecked = action in enabled
                setPadding(dp(10), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setOnCheckedChangeListener { _, _ -> saveMenuItems() }
            }
            menuCheckBoxes[action] = checkBox
            row.addView(checkBox)
            menuSection.addView(row)
        }
        root.addView(menuSection)

        // Privacy
        val privacy = section("Privacy")
        privacy.addView(spacer(8))
        privacy.addView(
            text(
                "The accessibility service only performs the action you " +
                    "tap. It cannot read screen content, and this app has " +
                    "no internet permission.",
                13.5f, textSecondary
            )
        )
        root.addView(privacy)

        return ScrollView(this).apply {
            setBackgroundColor(bg)
            isVerticalScrollBarEnabled = false
            addView(root)
        }
    }

    private fun updatePreview() {
        if (!::previewOrb.isInitialized) return
        val size = dp(Prefs.sizeDp(this))
        previewOrb.layoutParams = FrameLayout.LayoutParams(size, size).apply {
            gravity = Gravity.CENTER
        }
        previewOrb.alpha = Prefs.opacity(this) / 100f
        previewOrb.invalidate()
    }

    private fun iconFor(action: Action): Int = when (action) {
        Action.MENU -> R.drawable.ic_menu
        Action.HOME -> R.drawable.ic_home
        Action.BACK -> R.drawable.ic_back
        Action.RECENTS -> R.drawable.ic_recents
        Action.NOTIFICATIONS -> R.drawable.ic_notifications
        Action.QUICK_SETTINGS -> R.drawable.ic_quick_settings
        Action.SCREENSHOT -> R.drawable.ic_screenshot
        Action.VOLUME_UP -> R.drawable.ic_volume_up
        Action.VOLUME_DOWN -> R.drawable.ic_volume_down
        Action.LOCK -> R.drawable.ic_lock
        Action.POWER -> R.drawable.ic_power
        Action.GESTURES -> R.drawable.ic_gestures
        Action.NONE -> R.drawable.ic_none
    }

    private fun seekBar(
        min: Int,
        max: Int,
        initial: Int,
        onChange: (Int) -> Unit
    ): SeekBar = SeekBar(this).apply {
        this.max = max - min
        progress = initial - min
        setPadding(dp(4), dp(10), dp(4), dp(10))
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                if (fromUser) onChange(value + min)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
    }

    private fun actionSpinner(
        initial: Action,
        onPick: (Action) -> Unit
    ): Spinner {
        val actions = Action.ASSIGNABLE
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            actions.map { it.label }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        return Spinner(this).apply {
            this.adapter = adapter
            background = rounded(Color.argb(24, 255, 255, 255), 14, cardStroke)
            setPadding(dp(14), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
            )
            setSelection(actions.indexOf(initial).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    (view as? TextView)?.setTextColor(textPrimary)
                    onPick(actions[position])
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
    }

    private fun saveMenuItems() {
        val selected = Action.DEFAULT_MENU.filter {
            menuCheckBoxes[it]?.isChecked == true
        }
        Prefs.setMenuItems(this, selected)
    }

    private fun chip(chip: TextView, on: Boolean, onLabel: String, offLabel: String) {
        chip.text = if (on) onLabel else offLabel
        chip.setTextColor(
            if (on) Color.rgb(110, 231, 168) else Color.rgb(252, 165, 165)
        )
        chip.background = rounded(
            if (on) Color.argb(36, 52, 211, 153) else Color.argb(36, 248, 113, 113),
            999
        )
    }

    private fun updateStatus() {
        if (!::overlayStatus.isInitialized) return
        chip(overlayStatus, Settings.canDrawOverlays(this), "Allowed", "Not allowed")
        chip(accessibilityStatus, AssistService.isEnabled(), "On", "Off")
    }
}
