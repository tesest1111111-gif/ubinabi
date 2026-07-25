package com.gestureapp

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var configManager: ConfigManager
    private lateinit var triggerContainer: LinearLayout
    private var triggerZones: List<TriggerZone> = mutableListOf()

    companion object {
        // Generate 12 preset hues evenly spaced around the color wheel
        private val PRESET_HUES = listOf(0f, 30f, 60f, 90f, 120f, 160f, 200f, 240f, 270f, 300f, 330f, 355f)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configManager = ConfigManager(this)
    }

    override fun onResume() {
        super.onResume()
        triggerZones = configManager.loadTriggerZones()

        when {
            !checkOverlayPermission() -> showOverlayPermissionDialog()
            !checkAccessibilityEnabled() -> showAccessibilityPrompt()
            else -> {
                setupMainUI()
                GestureService.showEdgeIndicators(true)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        GestureService.showEdgeIndicators(false)
    }

    private fun checkOverlayPermission(): Boolean = Settings.canDrawOverlays(this)

    private fun checkAccessibilityEnabled(): Boolean = GestureService.isRunning(this)

    private fun showOverlayPermissionDialog() {
        val dialogView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }

        dialogView.addView(TextView(this).apply {
            text = "◈"
            textSize = 48f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(200, 100, 180, 255))
        })

        dialogView.addView(TextView(this).apply {
            text = "手順 1/2：オーバーレイ許可"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 16, 0, 8)
        })

        dialogView.addView(TextView(this).apply {
            text = "ジェスチャートリガーを表示するために、他のアプリの上に表示する許可が必要です。\n\n次の画面で「このアプリの上に表示」をONにしてください。"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(180, 200, 200, 200))
        })

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("設定を開く") { _, _ ->
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
            .setNegativeButton("キャンセル") { _, _ -> finish() }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
                Color.argb(200, 100, 180, 255)
            )
        }
        dialog.show()
    }

    private fun showAccessibilityPrompt() {
        val dialogView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }

        dialogView.addView(TextView(this).apply {
            text = "♿"
            textSize = 48f
            gravity = Gravity.CENTER
        })

        dialogView.addView(TextView(this).apply {
            text = "手順 2/2：ユーザー補助を有効化"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 16, 0, 8)
        })

        dialogView.addView(TextView(this).apply {
            text = "システム操作（戻る・ホーム等）を実行するために、ユーザー補助機能の許可が必要です。\n\n次の画面で「インストール済みのアプリ」→「${getString(R.string.app_name)}」を探してONにしてください。"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(180, 200, 200, 200))
        })

        dialogView.addView(TextView(this).apply {
            text = "⚠ セキュリティ警告が表示されますが、安全なアプリです。「許可」を選択してください。"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(120, 255, 200, 100))
            setPadding(0, 12, 0, 0)
        })

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("設定を開く") { _, _ ->
                GestureService.openSettings(this@MainActivity)
            }
            .setNegativeButton("後で") { _, _ ->
                setupMainUI()
            }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
                Color.argb(200, 100, 180, 255)
            )
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(
                Color.argb(150, 200, 200, 200)
            )
        }
        dialog.show()
    }

    private fun setupMainUI() {
        setContentView(R.layout.activity_main)

        triggerContainer = findViewById(R.id.triggerContainer)
        val settingsContainer = findViewById<LinearLayout>(R.id.settingsContainer)
        settingsContainer.addView(createSettingsSection())

        rebuildTriggerList()
    }



    /**
     * Creates a clean setup card that only appears when permissions need attention.
     * Shows at the top of the settings section — not as a persistent status bar.
     */
    private fun createSetupCard(overlayGranted: Boolean, a11yEnabled: Boolean): View {
        val d = resources.displayMetrics.density
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(16, 12, 16, 4) }
            setBackgroundColor(Color.argb(15, 255, 200, 100))
        }

        // Icon + title
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = "⚙"
            textSize = 20f
            setPadding(0, 0, 8, 0)
        })
        titleRow.addView(TextView(this).apply {
            text = "セットアップが必要です"
            textSize = 16f
            setTextColor(Color.argb(220, 255, 255, 255))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        card.addView(titleRow)

        // List of missing permissions
        if (!overlayGranted) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 4)
            }
            row.addView(TextView(this).apply {
                text = "• オーバーレイ表示の許可"
                textSize = 14f
                setTextColor(Color.argb(200, 255, 200, 200))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = "設定"
                textSize = 13f
                setTextColor(Color.argb(200, 100, 180, 255))
                setPadding(8, 6, 8, 6)
                setBackgroundColor(Color.argb(20, 100, 180, 255))
                setOnClickListener {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
            })
            card.addView(row)
        }

        if (!a11yEnabled) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 4, 0, 0)
            }
            row.addView(TextView(this).apply {
                text = "• ユーザー補助機能を有効化"
                textSize = 14f
                setTextColor(Color.argb(200, 255, 200, 200))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = "設定"
                textSize = 13f
                setTextColor(Color.argb(200, 100, 180, 255))
                setPadding(8, 6, 8, 6)
                setBackgroundColor(Color.argb(20, 100, 180, 255))
                setOnClickListener { GestureService.openSettings(this@MainActivity) }
            })
            card.addView(row)
        }

        return card
    }

    private fun createSeparator(): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1
            ).apply { setMargins(24, 0, 24, 0) }
            setBackgroundColor(Color.argb(30, 255, 255, 255))
        }
    }

    private fun createSettingsSection(): LinearLayout {
        val settingsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // ── Setup status (only when permissions need attention) ──
        val overlayGranted = checkOverlayPermission()
        val a11yEnabled = checkAccessibilityEnabled()
        if (!overlayGranted || !a11yEnabled) {
            settingsLayout.addView(createSetupCard(overlayGranted, a11yEnabled))
        }

        settingsLayout.addView(TextView(this).apply {
            text = "その他設定"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(24, 24, 24, 12)
        })

        // ── Accent color (Hue picker) ──
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 12)
        }
        colorRow.addView(TextView(this).apply {
            text = "アクセントカラー"
            textSize = 17f
            setTextColor(Color.WHITE)
        })
        colorRow.addView(TextView(this).apply {
            text = "スライダーで色相を調整"
            textSize = 14f
            setTextColor(Color.argb(150, 180, 180, 180))
            setPadding(0, 0, 0, 8)
        })

        val currentAccent = configManager.getAccentColor()
        val hsv = FloatArray(3)
        Color.colorToHSV(currentAccent, hsv)
        var currentHue = hsv[0]

        // Preview circle + slider row
        val d = resources.displayMetrics.density
        val pickerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val previewSize = (40f * d).toInt()
        val previewDot = View(this).apply {
            layoutParams = ViewGroup.LayoutParams(previewSize, previewSize)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentAccent)
            }
        }
        pickerRow.addView(previewDot)
        val previewRef = previewDot

        val hueSeekBar = SeekBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { setMargins(16, 0, 0, 0) }
            max = 360
            progress = currentHue.toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    currentHue = progress.toFloat().coerceIn(0f, 360f)
                    val color = Color.HSVToColor(floatArrayOf(currentHue, 0.65f, 0.95f))
                    (previewRef.background as? GradientDrawable)?.setColor(color)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val color = Color.HSVToColor(floatArrayOf(currentHue, 0.65f, 0.95f))
                    configManager.saveAccentColor(color)
                    GestureService.showEdgeIndicators(true)
                }
            })
        }
        pickerRow.addView(hueSeekBar)
        colorRow.addView(pickerRow)

        // Preset color dots (quick select)
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 0)
        }
        for (hue in PRESET_HUES) {
            val presetColor = Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.95f))
            val dotSize = (24f * d).toInt()
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                    setMargins(0, 0, 8, 0)
                }
                val isSelected = kotlin.math.abs(hue - currentHue) < 8f ||
                    (hue == 355f && (currentHue > 347f || currentHue < 13f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(presetColor)
                    setStroke(
                        if (isSelected) (2.5f * d).toInt() else 0,
                        Color.WHITE
                    )
                }
                setOnClickListener {
                    currentHue = hue
                    val color = Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.95f))
                    (previewRef.background as? GradientDrawable)?.setColor(color)
                    for (i in 0 until presetRow.childCount) {
                        val child = presetRow.getChildAt(i)
                        val bg = child.background as? GradientDrawable
                        bg?.setStroke(
                            if (i == PRESET_HUES.indexOf(hue)) (2.5f * d).toInt() else 0,
                            Color.WHITE
                        )
                    }
                    hueSeekBar.progress = hue.toInt()
                    configManager.saveAccentColor(color)
                    GestureService.showEdgeIndicators(true)
                }
            }
            presetRow.addView(dot)
        }
        colorRow.addView(presetRow)
        settingsLayout.addView(colorRow)

        settingsLayout.addView(createToggleRow(
            "バイブレーション",
            "ジェスチャー時に振動",
            configManager.isVibrationEnabled()
        ) { enabled ->
            configManager.saveVibrationEnabled(enabled)
        })

        // ── Long swipe threshold ──
        val thresholdRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 12, 24, 12)
        }
        thresholdRow.addView(TextView(this).apply {
            text = "ロングスワイプ判定距離"
            textSize = 17f
            setTextColor(Color.WHITE)
        })
        val thresholdLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.argb(150, 180, 180, 180))
        }
        thresholdRow.addView(thresholdLabel)
        var currentThreshold = configManager.getLongSwipeThreshold()
        thresholdLabel.text = "画面幅の ${(currentThreshold * 100).toInt()}%"
        thresholdRow.addView(SeekBar(this).apply {
            max = 60
            progress = ((currentThreshold - 0.2f) * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    currentThreshold = (progress / 100f + 0.2f).coerceIn(0.2f, 0.8f)
                    thresholdLabel.text = "画面幅の ${(currentThreshold * 100).toInt()}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    configManager.saveLongSwipeThreshold(currentThreshold)
                }
            })
        })
        settingsLayout.addView(thresholdRow)

        settingsLayout.addView(createSeparator())

        settingsLayout.addView(TextView(this).apply {
            text = "バッテリー最適化"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(24, 24, 24, 12)
        })

        settingsLayout.addView(TextView(this).apply {
            text = "一部の端末ではバッテリー節約機能によりサービスが停止する場合があります。\nバッテリー最適化を無効にすると安定して動作します。"
            textSize = 15f
            setTextColor(Color.argb(180, 200, 200, 200))
            setPadding(24, 0, 24, 16)
        })

        settingsLayout.addView(createBatteryOptRow())

        settingsLayout.addView(TextView(this).apply {
            text = "設定をリセット"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(150, 255, 100, 100))
            setPadding(24, 24, 24, 24)
            setOnClickListener { showResetConfirmDialog() }
        })

        return settingsLayout
    }

    private fun createBatteryOptRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }

        // Auto-detect manufacturer
        val manufacturer = Build.MANUFACTURER.lowercase()
        val manufacturerLabel = when {
            manufacturer.contains("xiaomi") -> "Xiaomi"
            manufacturer.contains("huawei") -> "Huawei"
            manufacturer.contains("oppo") || manufacturer.contains("realme") -> "OPPO/Realme"
            manufacturer.contains("samsung") -> "Samsung"
            manufacturer.contains("google") || manufacturer.contains("pixel") -> "Google Pixel"
            else -> null
        }

        // Detected device banner (if known)
        if (manufacturerLabel != null) {
            row.addView(TextView(this).apply {
                text = "📱 ${manufacturerLabel}を検出しました"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.argb(180, 180, 220, 180))
                setPadding(0, 4, 8, 4)
            })
        }

        // Battery optimization exemption
        row.addView(TextView(this).apply {
            text = "バッテリー最適化を無効化"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(200, 100, 180, 255))
            setPadding(0, 8, 0, 8)
            setBackgroundColor(Color.argb(20, 100, 180, 255))
            setOnClickListener {
                try {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } catch (_: Exception) {}
            }
        })

        row.addView(TextView(this).apply {
            text = "端末別の設定案内"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(150, 200, 200, 200))
            setPadding(0, 12, 0, 4)
            setOnClickListener { showBatteryGuideDialog() }
        })

        return row
    }

    private fun showBatteryGuideDialog() {
        val manufacturer = Build.MANUFACTURER.lowercase()

        data class Guide(val label: String, val steps: String, val detect: Boolean = false)

        val allGuides = listOf(
            Guide("Xiaomi (MIUI)", "設定 → アプリ → アプリ管理 → ジェスチャーナビ → バッテリー → 「バックグラウンド制限なし」\n設定 → アプリ → 権限管理 → 自動起動 → ジェスチャーナビをON",
                manufacturer.contains("xiaomi")),
            Guide("Huawei (EMUI)", "設定 → バッテリー → アプリ起動管理 → ジェスチャーナビ → 「手動管理」→ 全てON",
                manufacturer.contains("huawei")),
            Guide("OPPO / Realme (ColorOS)", "設定 → アプリ管理 → アプリ → ジェスチャーナビ → バッテリー → 「全面許可」",
                manufacturer.contains("oppo") || manufacturer.contains("realme")),
            Guide("Samsung (One UI)", "設定 → バッテリーとデバイスケア → バッテリー → バックグラウンド使用制限 → ジェスチャーナビをOFF",
                manufacturer.contains("samsung")),
            Guide("Google Pixel / その他", "設定 → アプリ → ジェスチャーナビ → バッテリー → 「制限なし」",
                manufacturer.contains("google") || manufacturer.contains("pixel") ||
                listOf("xiaomi", "huawei", "oppo", "realme", "samsung").none { manufacturer.contains(it) })
        )

        // Build guide text: detected device first, then others
        val sortedGuides = allGuides.sortedByDescending { it.detect }
        val guideText = sortedGuides.joinToString("\n\n") { guide ->
            val marker = if (guide.detect) "▶" else " "
            "${marker} ${guide.label}\n${guide.steps}"
        }

        AlertDialog.Builder(this)
            .setTitle("端末別ガイド")
            .setMessage(guideText)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showResetConfirmDialog() {
        AlertDialog.Builder(this)
            .setTitle("設定をリセット")
            .setMessage("すべての設定をデフォルトに戻しますか？")
            .setPositiveButton("リセット") { _, _ ->
                configManager.clearAll()
                triggerZones = configManager.loadTriggerZones()
                setupMainUI()
                GestureService.refresh()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun createToggleRow(
        title: String,
        description: String,
        initialValue: Boolean,
        onChange: (Boolean) -> Unit
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 12, 24, 12)
        }

        val textLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        }

        textLayout.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTextColor(Color.WHITE)
        })

        textLayout.addView(TextView(this).apply {
            text = description
            textSize = 14f
            setTextColor(Color.argb(150, 180, 180, 180))
        })

        row.addView(textLayout)

        row.addView(Switch(this).apply {
            isChecked = initialValue
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        })

        return row
    }

    private fun rebuildTriggerList() {
        triggerContainer.removeAllViews()
        triggerZones = configManager.loadTriggerZones()
        GestureService.showEdgeIndicators(true)

        if (triggerZones.isEmpty()) {
            triggerContainer.addView(TextView(this).apply {
                text = "トリガーゾーンが設定されていません"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.argb(120, 200, 200, 200))
                setPadding(24, 32, 24, 32)
            })
            return
        }

        for (zone in triggerZones) {
            triggerContainer.addView(createTriggerCard(zone))
        }
    }

    private fun createTriggerCard(zone: TriggerZone): View {
        val card = layoutInflater.inflate(R.layout.item_trigger_zone, null) as LinearLayout

        val titleView = card.findViewById<TextView>(R.id.zoneTitle)
        val switchView = card.findViewById<Switch>(R.id.zoneEnabled)
        val actionsLayout = card.findViewById<LinearLayout>(R.id.actionsLayout)

        titleView.text = zone.position.label

        switchView.isChecked = zone.enabled
        switchView.setOnCheckedChangeListener { _, isChecked ->
            val zones = configManager.loadTriggerZones().toMutableList()
            val idx = zones.indexOfFirst { it.id == zone.id }
            if (idx >= 0) {
                zones[idx] = zones[idx].copy(enabled = isChecked)
                configManager.saveTriggerZones(zones)
                rebuildTriggerList()
                GestureService.refresh()
            }
        }

        for (action in zone.actions.take(5)) {
            actionsLayout.addView(TextView(this).apply {
                text = "${action.symbol} ${action.label}"
                textSize = 13f
                setTextColor(Color.argb(200, 200, 200, 200))
                setPadding(8, 4, 8, 4)
                setBackgroundColor(Color.argb(30, 200, 200, 200))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 2, 6, 2) }
            })
        }
        if (zone.actions.size > 5) {
            actionsLayout.addView(TextView(this).apply {
                text = "+${zone.actions.size - 5}"
                textSize = 11f
                setTextColor(Color.argb(150, 150, 150, 150))
                gravity = Gravity.CENTER
            })
        }

        card.setOnClickListener { showEditTriggerDialog(zone) }
        return card
    }

    /** Helper: creates a labeled SeekBar row and attaches it to parent */
    private fun createSliderRow(
        parent: LinearLayout,
        label: String,
        initialProgress: Int,
        max: Int,
        onChanged: (Int) -> Unit
    ) {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 16f
            setTextColor(Color.argb(180, 200, 200, 200))
            setPadding(0, 16, 0, 4)
        })
        parent.addView(SeekBar(this).apply {
            this.max = max
            progress = initialProgress.coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                    onChanged(prog)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
    }

    private fun showEditTriggerDialog(zone: TriggerZone) {
        showTriggerConfigDialog(zone, isNew = false)
    }

    private var currentAppPackages: List<String> = emptyList()
    private var currentAppShortcutIds: List<String> = emptyList()

    private fun showTriggerConfigDialog(zone: TriggerZone, isNew: Boolean) {
        val dialogTitle = if (isNew) "新しいトリガーを追加" else "トリガーを編集"

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 8)
        }

        rootLayout.addView(TextView(this).apply {
            text = "スワイプ距離ごとのアクション"
            textSize = 16f
            setTextColor(Color.argb(180, 200, 200, 200))
            setPadding(0, 16, 0, 4)
        })

        val paddedActions = zone.actions.toMutableList()
        while (paddedActions.size < 2) paddedActions.add(ActionType.BACK)
        val slotActions = paddedActions.take(2).toMutableList()

        val slotDefinitions = listOf(
            Pair("↕", "ショートスワイプ（軽く）"),
            Pair("↕↕", "ロングスワイプ（限界まで）")
        )
        val slotSpinners = mutableListOf<Spinner>()
        currentAppPackages = zone.appPackages
        currentAppShortcutIds = zone.appShortcutIds

        for (i in 0..1) {
            val (iconText, label) = slotDefinitions[i]

            val slotRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8, 6, 8, 6)
            }

            slotRow.addView(TextView(this).apply {
                text = iconText
                textSize = 18f
                setTextColor(Color.argb(200, 200, 200, 200))
                minWidth = 36
                gravity = Gravity.CENTER
            })

            val labelCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { setMargins(8, 0, 8, 0) }
            }

            labelCol.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(Color.argb(200, 220, 220, 220))
            })

            val spinner = Spinner(this, Spinner.MODE_DROPDOWN)
            val actionNames = ActionType.entries.map { "${it.symbol} ${it.label}" }
            val adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_item,
                actionNames
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            spinner.adapter = adapter

            val currentIdx = ActionType.entries.indexOf(
                slotActions.getOrElse(i) { ActionType.BACK }
            )
            spinner.setSelection(if (currentIdx >= 0) currentIdx else 0)
            slotSpinners.add(spinner)

            labelCol.addView(spinner)
            slotRow.addView(labelCol)
            rootLayout.addView(slotRow)
        }

        // ── Independent app picker for slot 0 (separate from grid apps) ──
        var slot0Pkg = zone.slot0AppPackage
        var slot0ScId = zone.slot0AppShortcutId
        val slot0AppRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 4, 8, 4)
            visibility = View.GONE
        }
        val slot0AppLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.argb(200, 200, 200, 200))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        fun updateSlot0AppLabel() {
            if (slot0Pkg.isNotEmpty()) {
                try {
                    val info = packageManager.getApplicationInfo(slot0Pkg, 0)
                    val label = packageManager.getApplicationLabel(info)
                    slot0AppLabel.text = "起動: ${label}"
                } catch (_: Exception) {
                    slot0AppLabel.text = "起動: $slot0Pkg"
                }
            } else {
                slot0AppLabel.text = "起動するアプリを選択してください"
            }
        }

        slot0AppRow.addView(slot0AppLabel)
        slot0AppRow.addView(TextView(this).apply {
            text = "変更"
            textSize = 14f
            setTextColor(Color.argb(200, 100, 180, 255))
            setPadding(12, 4, 4, 4)
            setOnClickListener {
                pickAppWithShortcut { newPkg, newScId ->
                    slot0Pkg = newPkg
                    slot0ScId = newScId
                    updateSlot0AppLabel()
                }
            }
        })
        rootLayout.addView(slot0AppRow)
        updateSlot0AppLabel()

        // ── App grid preview (shown when slot 1 is LAUNCH_APP) ──
        val gridPickerRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 4, 8, 4)
        }
        gridPickerRow.addView(TextView(this).apply {
            text = "ロングスワイプで起動するアプリ"
            textSize = 16f
            setTextColor(Color.argb(180, 200, 200, 200))
            setPadding(0, 12, 0, 4)
        })

        val d2 = resources.displayMetrics.density
        val cellSize = (52f * d2).toInt()
        val cellGap = (6f * d2).toInt()
        val isVertical = zone.position != EdgePosition.BOTTOM
        val gridRows = if (isVertical) 3 else 2
        val gridCols = if (isVertical) 2 else 3

        val gridContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        fun refreshAppGrid() {
            gridContainer.removeAllViews()
            val pkgs = currentAppPackages.toMutableList()
            val scIds = currentAppShortcutIds.toMutableList()
            while (pkgs.size < 6) { pkgs.add(""); scIds.add("") }

            for (row in 0 until gridRows) {
                val rowLayout = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                for (col in 0 until gridCols) {
                    val idx = row * gridCols + col
                    val cellContainer = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(cellSize, cellSize).apply {
                            setMargins(cellGap / 2, cellGap / 2, cellGap / 2, cellGap / 2)
                        }
                        setBackgroundColor(Color.argb(30, 255, 255, 255))

                        val pkg = pkgs[idx]
                        val scId = scIds[idx]
                        if (pkg.isNotEmpty()) {
                            try {
                                val info = packageManager.getApplicationInfo(pkg, 0)
                                val icon = packageManager.getApplicationIcon(info)
                                val iconSize2 = (24f * d2).toInt()
                                addView(ImageView(this@MainActivity).apply {
                                    setImageDrawable(icon)
                                    layoutParams = ViewGroup.LayoutParams(iconSize2, iconSize2)
                                })
                                val label = if (scId.isNotEmpty()) scId.take(6) else packageManager.getApplicationLabel(info).toString().take(6)
                                addView(TextView(this@MainActivity).apply {
                                    text = label
                                    textSize = 9f
                                    setTextColor(Color.argb(180, 200, 200, 200))
                                })
                            } catch (_: Exception) {
                                addView(TextView(this@MainActivity).apply {
                                    text = "?"; textSize = 20f
                                    setTextColor(Color.argb(100, 200, 200, 200))
                                })
                            }
                        } else {
                            addView(TextView(this@MainActivity).apply {
                                text = "+"; textSize = 24f
                                setTextColor(Color.argb(80, 200, 200, 200))
                            })
                        }

                        setOnClickListener {
                            val pList = currentAppPackages.toMutableList()
                            val sList = currentAppShortcutIds.toMutableList()
                            while (pList.size <= idx) { pList.add(""); sList.add("") }

                            if (pkg.isNotEmpty()) {
                                val options = arrayOf("変更", "削除", "キャンセル")
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("スロット ${idx + 1}")
                                    .setItems(options) { _, which ->
                                        when (which) {
                                            0 -> pickAppWithShortcut { newPkg, newScId ->
                                                pList[idx] = newPkg; sList[idx] = newScId
                                                currentAppPackages = pList.filter { it.isNotEmpty() }
                                                currentAppShortcutIds = sList.take(currentAppPackages.size)
                                                refreshAppGrid()
                                            }
                                            1 -> {
                                                pList[idx] = ""; sList[idx] = ""
                                                currentAppPackages = pList.filter { it.isNotEmpty() }
                                                currentAppShortcutIds = sList.take(currentAppPackages.size)
                                                refreshAppGrid()
                                            }
                                        }
                                    }
                                    .show()
                            } else {
                                pickAppWithShortcut { newPkg, newScId ->
                                    pList[idx] = newPkg; sList[idx] = newScId
                                    currentAppPackages = pList.filter { it.isNotEmpty() }
                                    currentAppShortcutIds = sList.take(currentAppPackages.size)
                                    refreshAppGrid()
                                }
                            }
                        }
                    }
                    rowLayout.addView(cellContainer)
                }
                gridContainer.addView(rowLayout)
            }
        }
        gridPickerRow.addView(gridContainer)

        gridPickerRow.addView(TextView(this@MainActivity).apply {
            text = "セルをタップしてアプリを割り当て"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.argb(100, 200, 200, 200))
            setPadding(0, 4, 0, 0)
        })

        fun updateVisibility() {
            val launchAppIdx = ActionType.entries.indexOf(ActionType.LAUNCH_APP)
            val isSlot0LaunchApp = slotSpinners.getOrNull(0)?.selectedItemPosition == launchAppIdx
            val isSlot1LaunchApp = slotSpinners.getOrNull(1)?.selectedItemPosition == launchAppIdx
            slot0AppRow.visibility = if (isSlot0LaunchApp) View.VISIBLE else View.GONE
            gridPickerRow.visibility = if (isSlot1LaunchApp) View.VISIBLE else View.GONE
        }
        val itemListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                updateVisibility()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        slotSpinners.getOrNull(0)?.onItemSelectedListener = itemListener
        slotSpinners.getOrNull(1)?.onItemSelectedListener = itemListener
        updateVisibility()
        refreshAppGrid()
        rootLayout.addView(gridPickerRow)

        // Refactored: use helper method for slider creation
        var currentOffset = zone.offsetPercent
        var currentSize = zone.sizePercent
        var currentThickness = zone.touchWidth
        val defaultHoldMs = 200
        var currentHoldMs = zone.holdDurationMs ?: defaultHoldMs

        createSliderRow(rootLayout, "位置オフセット", (currentOffset * 100).toInt(), 100) { p ->
            currentOffset = p / 100f
        }
        createSliderRow(rootLayout, "ゾーンの長さ", (currentSize * 100).toInt(), 100) { p ->
            currentSize = p.coerceIn(10, 100) / 100f
        }
        createSliderRow(rootLayout, "検知範囲の幅", (currentThickness - 8).coerceIn(0, 80), 80) { p ->
            currentThickness = (p + 8).coerceIn(8, 88)
        }

        // ── Hold duration per zone ──
        val holdRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 4, 8, 4)
        }
        holdRow.addView(TextView(this).apply {
            text = "長判定までのホールド時間"
            textSize = 16f
            setTextColor(Color.argb(180, 200, 200, 200))
            setPadding(0, 16, 0, 4)
        })
        val holdLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.argb(150, 180, 180, 180))
        }
        holdRow.addView(holdLabel)
        holdLabel.text = "${currentHoldMs}ms（デフォルト: ${defaultHoldMs}ms）"
        val holdSeekBar = SeekBar(this).apply {
            max = 50
            progress = (currentHoldMs - 50) / 5
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    currentHoldMs = (progress * 5 + 50).coerceIn(50, 300)
                    holdLabel.text = if (currentHoldMs == defaultHoldMs) {
                        "${currentHoldMs}ms（デフォルト値）"
                    } else {
                        "${currentHoldMs}ms（デフォルト: ${defaultHoldMs}ms）"
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        holdRow.addView(holdSeekBar)
        holdRow.addView(TextView(this).apply {
            text = "デフォルト値(200ms)と同じにすると個別設定を解除"
            textSize = 11f
            setTextColor(Color.argb(80, 180, 180, 180))
        })
        rootLayout.addView(holdRow)

        val dialog = AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setView(rootLayout)
            .setPositiveButton("保存") { _, _ ->
                // Save null (use default 200ms) if user chose the default value
                val finalHoldMs = if (currentHoldMs == defaultHoldMs) null else currentHoldMs

                val updatedZone = zone.copy(
                    position = zone.position,
                    offsetPercent = currentOffset,
                    sizePercent = currentSize,
                    touchWidth = currentThickness,
                    holdDurationMs = finalHoldMs,
                    actions = slotSpinners.map { sp -> ActionType.entries[sp.selectedItemPosition] },
                    appPackages = currentAppPackages,
                    appShortcutIds = currentAppShortcutIds,
                    slot0AppPackage = slot0Pkg,
                    slot0AppShortcutId = slot0ScId
                )
                val zones = configManager.loadTriggerZones().toMutableList()
                val idx = zones.indexOfFirst { it.id == zone.id }
                if (idx >= 0) {
                    zones[idx] = updatedZone
                } else {
                    zones.add(updatedZone)
                }
                configManager.saveTriggerZones(zones)
                triggerZones = zones
                rebuildTriggerList()
                GestureService.refresh()
            }
            .setNegativeButton("キャンセル", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(
                Color.argb(150, 200, 200, 200)
            )
        }

        dialog.show()
    }

    /** Data class for a pickable item (app or shortcut) */
    private data class PickerItem(
        val label: String,
        val pkg: String,
        val shortcutId: String = "",
        val isShortcut: Boolean = false
    )

    private fun pickAppWithShortcut(onResult: (String, String) -> Unit) {
        val pkgManager = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pkgManager.queryIntentActivities(mainIntent, 0)
            .sortedBy { it.loadLabel(pkgManager).toString() }

        // Build flat list: app (with icon) + its shortcuts (indented)
        val items = mutableListOf<PickerItem>()
        val d = resources.displayMetrics.density

        for (app in apps) {
            val pkg = app.activityInfo.packageName
            val appLabel = app.loadLabel(pkgManager).toString()
            items.add(PickerItem(label = appLabel, pkg = pkg))

            // Query shortcuts for this app
            val shortcuts = queryShortcuts(pkg)
            if (shortcuts != null) {
                for (sc in shortcuts) {
                    val scLabel = sc.shortLabel?.toString() ?: sc.id
                    items.add(PickerItem(
                        label = "  └ $scLabel",
                        pkg = pkg,
                        shortcutId = sc.id,
                        isShortcut = true
                    ))
                }
            }
        }

        val listView = ListView(this)
        val adapter = object : ArrayAdapter<PickerItem>(this, android.R.layout.simple_list_item_1, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent) as TextView
                val item = items[position]
                view.text = item.label
                view.setPadding(
                    if (item.isShortcut) (48f * d).toInt() else 16,
                    8, 16, 8
                )
                if (item.isShortcut) {
                    view.setTextColor(Color.argb(180, 180, 180, 200))
                    view.textSize = 13f
                    view.setCompoundDrawables(null, null, null, null)
                } else {
                    view.setTextColor(Color.argb(220, 220, 220, 220))
                    view.textSize = 15f
                    try {
                        val icon = packageManager.getApplicationIcon(item.pkg)
                        val iconSize = (24f * d).toInt()
                        icon.setBounds(0, 0, iconSize, iconSize)
                        view.setCompoundDrawables(icon, null, null, null)
                    } catch (_: Exception) {
                        view.setCompoundDrawables(null, null, null, null)
                    }
                    view.compoundDrawablePadding = 8
                }
                return view
            }
        }
        listView.adapter = adapter
        listView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (500f * d).toInt()
        )

        val dialog = AlertDialog.Builder(this)
            .setTitle("アプリ／ショートカットを選択")
            .setView(listView)
            .setNegativeButton("キャンセル", null)
            .create()

        listView.setOnItemClickListener { _, _, position, _ ->
            val item = items[position]
            dialog.dismiss()
            onResult(item.pkg, item.shortcutId)
        }

        dialog.show()
    }

    private fun queryShortcuts(pkg: String): List<android.content.pm.ShortcutInfo>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return null
        return try {
            val launcherApps = getSystemService(android.content.pm.LauncherApps::class.java)
            val query = android.content.pm.LauncherApps.ShortcutQuery()
            query.setQueryFlags(
                android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            query.setPackage(pkg)
            launcherApps.getShortcuts(query, android.os.Process.myUserHandle())
        } catch (_: Exception) { null }
    }
}
