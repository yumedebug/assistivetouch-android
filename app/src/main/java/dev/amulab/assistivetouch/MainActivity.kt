package dev.amulab.assistivetouch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
            setBackgroundColor(Color.rgb(18, 18, 18))
        }
        root.addView(title("AssistiveTouch"))
        root.addView(body("広告なし・トラッキングなしのフローティングボタンです。画面内容は読み取りません"))
        statusView = body("")
        root.addView(statusView)

        root.addView(section("有効化"))
        root.addView(button("ユーザー補助サービスを開く") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("他のアプリの上に表示を許可する") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        })
        root.addView(switchRow("フローティングボタンを表示", prefs.enabled) {
            prefs.enabled = it
            AssistiveTouchService.instance?.refreshOverlay()
        })

        root.addView(section("ボタン"))
        root.addView(sliderRow("サイズ", prefs.buttonSizeDp, 36, 96, "dp") {
            prefs.buttonSizeDp = it
        })
        root.addView(sliderRow("不透明度", prefs.opacityPercent, 20, 100, "%") {
            prefs.opacityPercent = it
        })
        root.addView(sliderRow("待機時の不透明度", prefs.idleOpacityPercent, 10, 100, "%") {
            prefs.idleOpacityPercent = it
        })
        root.addView(switchRow("画面端に吸着", prefs.snapToEdge) { prefs.snapToEdge = it })
        root.addView(switchRow("振動フィードバック", prefs.vibrate) { prefs.vibrate = it })

        root.addView(section("タップへの割り当て"))
        root.addView(actionSpinner("単一タップ", prefs.singleTapAction) {
            prefs.singleTapAction = it
        })
        root.addView(actionSpinner("ダブルタップ", prefs.doubleTapAction) {
            prefs.doubleTapAction = it
        })
        root.addView(actionSpinner("長押し", prefs.longPressAction) {
            prefs.longPressAction = it
        })
        root.addView(gestureSpinner())

        root.addView(section("メニュー"))
        root.addView(body("表示する項目と順番を選びます。上へで前に移動します"))
        root.addView(menuCustomizeView())

        root.addView(section("カスタムジェスチャ"))
        root.addView(body("座標は画面に対する0から1000の相対値です。タップ、ダブルタップ、長押し、スワイプ、ピンチイン、ピンチアウトを実行できます"))
        root.addView(gestureListView())
        root.addView(button("ジェスチャを追加") { editGesture(null) })

        root.addView(section("権限について"))
        root.addView(body("ユーザー補助サービスはホーム、戻る、最近のアプリ、通知、クイック設定、スクリーンショット、画面ロック、電源メニューとジェスチャ実行に使います。画面内容の取得は無効です。他のアプリの上に表示はフローティングボタンとメニューの描画に使います。インターネット権限はありません"))

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        if (!::statusView.isInitialized) return
        val serviceOn = AssistiveTouchService.instance != null
        val overlayOn = Settings.canDrawOverlays(this)
        statusView.text = buildString {
            append("ユーザー補助サービス: ")
            append(if (serviceOn) "有効" else "未有効")
            append("\n他のアプリの上に表示: ")
            append(if (overlayOn) "許可済み" else "未許可")
            if (serviceOn && overlayOn && prefs.enabled) {
                append("\nフローティングボタンは表示中です")
            }
        }
    }

    // -- Menu customization -------------------------------------------------

    private fun menuCustomizeView(): View {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun rebuild() {
            container.removeAllViews()
            val enabled = prefs.menuItems
            val ordered = enabled + Action.menuActions.filter { it !in enabled }
            for ((index, action) in ordered.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(CheckBox(this).apply {
                    text = action.label
                    setTextColor(Color.rgb(242, 242, 242))
                    isChecked = action in enabled
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    )
                    setOnCheckedChangeListener { _, checked ->
                        val current = prefs.menuItems.toMutableList()
                        if (checked) {
                            if (action !in current) current.add(action)
                        } else {
                            if (current.size <= 1) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "メニュー項目は1つ以上必要です",
                                    Toast.LENGTH_SHORT
                                ).show()
                                isChecked = true
                                return@setOnCheckedChangeListener
                            }
                            current.remove(action)
                        }
                        prefs.menuItems = current
                        rebuild()
                    }
                })
                row.addView(smallButton("上へ") {
                    val current = prefs.menuItems.toMutableList()
                    val position = current.indexOf(action)
                    if (position > 0) {
                        current.removeAt(position)
                        current.add(position - 1, action)
                        prefs.menuItems = current
                        rebuild()
                    }
                })
                row.addView(smallButton("下へ") {
                    val current = prefs.menuItems.toMutableList()
                    val position = current.indexOf(action)
                    if (position in 0 until current.lastIndex) {
                        current.removeAt(position)
                        current.add(position + 1, action)
                        prefs.menuItems = current
                        rebuild()
                    }
                })
                container.addView(row)
                if (index == enabled.lastIndex && enabled.size < ordered.size) {
                    container.addView(body("ここから下は非表示"))
                }
            }
        }
        rebuild()
        return container
    }

    // -- Custom gestures ------------------------------------------------------

    private fun gestureListView(): View {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun rebuild() {
            container.removeAllViews()
            for (gesture in prefs.customGestures) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(TextView(this).apply {
                    text = "${gesture.name}（${gesture.type.label}）"
                    setTextColor(Color.rgb(242, 242, 242))
                    textSize = 15f
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    )
                })
                row.addView(smallButton("実行") {
                    val service = AssistiveTouchService.instance
                    if (service == null) {
                        Toast.makeText(
                            this@MainActivity,
                            "ユーザー補助サービスを有効にしてください",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        moveTaskToBack(true)
                        window.decorView.postDelayed(
                            { service.dispatchCustomGesture(gesture) },
                            600
                        )
                    }
                })
                row.addView(smallButton("編集") { editGesture(gesture) })
                row.addView(smallButton("削除") {
                    val current = prefs.customGestures.filter { it.id != gesture.id }
                    if (current.isEmpty()) {
                        Toast.makeText(
                            this@MainActivity,
                            "ジェスチャは1つ以上必要です",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        prefs.customGestures = current
                        rebuild()
                    }
                })
                container.addView(row)
            }
        }
        rebuild()
        return container
    }

    private fun editGesture(existing: CustomGesture?) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        val nameInput = EditText(this).apply {
            hint = "名前"
            setText(existing?.name ?: "新しいジェスチャ")
        }
        form.addView(nameInput)
        val typeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                GestureType.entries.map { it.label }
            )
            setSelection(existing?.type?.ordinal ?: 0)
        }
        form.addView(labeled("種類", typeSpinner))
        val startX = numberInput("開始X（0-1000）", existing?.startX ?: 500)
        val startY = numberInput("開始Y（0-1000）", existing?.startY ?: 500)
        val endX = numberInput("終了X（0-1000）", existing?.endX ?: 500)
        val endY = numberInput("終了Y（0-1000）", existing?.endY ?: 300)
        val duration = numberInput("時間ms", (existing?.durationMs ?: 250).toInt())
        form.addView(startX)
        form.addView(startY)
        form.addView(endX)
        form.addView(endY)
        form.addView(duration)
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "ジェスチャを追加" else "ジェスチャを編集")
            .setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton("保存") { _, _ ->
                val gesture = CustomGesture(
                    id = existing?.id ?: "g-${System.currentTimeMillis()}",
                    name = nameInput.text.toString().ifBlank { "ジェスチャ" },
                    type = GestureType.entries[typeSpinner.selectedItemPosition],
                    startX = startX.text.toString().toIntOrNull()?.coerceIn(0, 1000) ?: 500,
                    startY = startY.text.toString().toIntOrNull()?.coerceIn(0, 1000) ?: 500,
                    endX = endX.text.toString().toIntOrNull()?.coerceIn(0, 1000) ?: 500,
                    endY = endY.text.toString().toIntOrNull()?.coerceIn(0, 1000) ?: 500,
                    durationMs = (duration.text.toString().toLongOrNull() ?: 250)
                        .coerceIn(50, 5000)
                )
                val current = prefs.customGestures.toMutableList()
                val index = current.indexOfFirst { it.id == gesture.id }
                if (index >= 0) current[index] = gesture else current.add(gesture)
                prefs.customGestures = current
                recreate()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    // -- Small view helpers ---------------------------------------------------

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 28f
        setTextColor(Color.rgb(242, 242, 242))
        setPadding(0, 0, 0, dp(8))
    }

    private fun section(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 19f
        setTextColor(Color.rgb(127, 200, 248))
        setPadding(0, dp(24), 0, dp(8))
    }

    private fun body(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(Color.rgb(184, 184, 184))
        setPadding(0, dp(4), 0, dp(8))
    }

    private fun button(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
    }

    private fun smallButton(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        textSize = 12f
        setOnClickListener { onClick() }
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        return Switch(this).apply {
            text = label
            setTextColor(Color.rgb(242, 242, 242))
            textSize = 16f
            isChecked = checked
            setPadding(0, dp(8), 0, dp(8))
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
    }

    private fun sliderRow(
        label: String,
        initial: Int,
        min: Int,
        max: Int,
        unit: String,
        onChange: (Int) -> Unit
    ): View {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val valueView = body("$label: $initial$unit")
        container.addView(valueView)
        container.addView(SeekBar(this).apply {
            this.max = max - min
            progress = initial - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = min + progress
                    valueView.text = "$label: $value$unit"
                    if (fromUser) onChange(value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        })
        return container
    }

    private fun actionSpinner(label: String, selected: Action, onChange: (Action) -> Unit): View {
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                Action.entries.map { it.label }
            )
            setSelection(selected.ordinal)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    onChange(Action.entries[position])
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            }
        }
        return labeled(label, spinner)
    }

    private fun gestureSpinner(): View {
        val gestures = prefs.customGestures
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                gestures.map { it.name }
            )
            val selected = gestures.indexOfFirst { it.id == prefs.tapGestureId }
            if (selected >= 0) setSelection(selected)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.tapGestureId = gestures[position].id
                }

                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            }
        }
        return labeled("カスタムジェスチャ割り当て", spinner)
    }

    private fun labeled(label: String, view: View): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            addView(body(label))
            addView(view)
        }
    }

    private fun numberInput(hint: String, value: Int): EditText = EditText(this).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(value.toString())
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
