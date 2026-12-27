package io.github.yumedebug.assistivetouch

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/**
 * Settings screen. Dark theme, vector icons, no ads, no tracking,
 * no network. Everything is stored in local SharedPreferences.
 */
class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private val menuCheckBoxes = mutableMapOf<Action, CheckBox>()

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

    private fun text(value: String, size: Float = 16f, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.rgb(242, 244, 248))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(6))
        }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setTextColor(Color.rgb(16, 18, 22))
            setBackgroundColor(Color.rgb(124, 196, 255))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
        }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
            setBackgroundColor(Color.rgb(16, 18, 22))
        }

        root.addView(text("AssistiveTouch", 26f, bold = true))
        root.addView(
            text(
                "Ad-free, open source floating button. " +
                    "No tracking, no network, no data collection.",
                14f
            )
        )
        statusText = text("", 14f)
        root.addView(statusText)

        root.addView(text("Setup", 19f, bold = true))
        root.addView(button("1. Allow display over other apps") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        })
        root.addView(button("2. Enable accessibility service") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(
                this,
                "Find AssistiveTouch in Installed apps and turn it on",
                Toast.LENGTH_LONG
            ).show()
        })
        root.addView(button("Start floating button") {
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
        })
        root.addView(button("Stop floating button") {
            OverlayService.stop(this)
            updateStatus()
        })

        root.addView(text("Button", 19f, bold = true))
        root.addView(text("Opacity"))
        root.addView(seekBar(20, 100, Prefs.opacity(this)) { value ->
            Prefs.setOpacity(this, value)
            OverlayService.refresh(this)
        })
        root.addView(text("Size (dp)"))
        root.addView(seekBar(40, 80, Prefs.sizeDp(this)) { value ->
            Prefs.setSizeDp(this, value)
            OverlayService.refresh(this)
        })

        root.addView(text("Tap actions", 19f, bold = true))
        root.addView(text("Single tap"))
        root.addView(actionSpinner(Prefs.tapAction(this)) {
            Prefs.setTapAction(this, it)
        })
        root.addView(text("Double tap"))
        root.addView(actionSpinner(Prefs.doubleTapAction(this)) {
            Prefs.setDoubleTapAction(this, it)
        })
        root.addView(text("Long press"))
        root.addView(actionSpinner(Prefs.longPressAction(this)) {
            Prefs.setLongPressAction(this, it)
        })

        root.addView(text("Menu items", 19f, bold = true))
        root.addView(text("Choose what appears in the menu", 14f))
        val enabled = Prefs.menuItems(this).toSet()
        for (action in Action.DEFAULT_MENU) {
            val checkBox = CheckBox(this).apply {
                text = action.label
                setTextColor(Color.rgb(242, 244, 248))
                isChecked = action in enabled
                setOnCheckedChangeListener { _, _ -> saveMenuItems() }
            }
            menuCheckBoxes[action] = checkBox
            root.addView(checkBox)
        }

        root.addView(text("Privacy", 19f, bold = true))
        root.addView(
            text(
                "The accessibility service only performs the action you " +
                    "tap. It cannot read screen content, and this app has " +
                    "no internet permission.",
                14f
            )
        )

        return ScrollView(this).apply { addView(root) }
    }

    private fun seekBar(
        min: Int,
        max: Int,
        initial: Int,
        onChange: (Int) -> Unit
    ): SeekBar = SeekBar(this).apply {
        this.max = max - min
        progress = initial - min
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
            setSelection(actions.indexOf(initial).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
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

    private fun updateStatus() {
        if (!::statusText.isInitialized) return
        val overlay = Settings.canDrawOverlays(this)
        val accessibility = AssistService.isEnabled()
        statusText.text =
            "Display over other apps: ${if (overlay) "allowed" else "not allowed"}\n" +
                "Accessibility service: ${if (accessibility) "on" else "off"}"
    }
}
