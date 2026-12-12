package dev.svitlo

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Настройка виджета «Світло»: геолокация → адрес → подочередь. */
class PowerConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var addressField: EditText
    private lateinit var queueField: EditText
    private lateinit var statusView: TextView
    private var city = ""
    private var street = ""
    private var house = ""

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED)
        setContentView(buildUi())
        loadSaved()
        if (savedInstanceState == null) detectLocation()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun glass(fill: Int = 0x14FFFFFF, stroke: Int = 0x33FFFFFF, radius: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun buildUi(): View {
        val scroll = ScrollView(this).apply { setBackgroundColor(0xFF07080B.toInt()) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(40))
        }
        scroll.addView(root)

        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
                top = bars.top
                bottom = bars.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }
            root.setPadding(dp(20), dp(28) + top, dp(20), dp(40) + bottom)
            insets
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.power_config_subtitle)
            textSize = 12f
            setTextColor(0xFF8A8A8E.toInt())
            setPadding(0, dp(2), 0, dp(14))
        })

        statusView = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFE8E8EC.toInt())
            setBackground(glass())
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        root.addView(statusView)

        root.addView(TextView(this).apply {
            text = getString(R.string.power_address_label).uppercase()
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(0xFF8A8A8E.toInt())
            setPadding(0, dp(20), 0, dp(6))
        })
        addressField = EditText(this).apply {
            hint = getString(R.string.power_address_hint)
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6E6E73.toInt())
            inputType = InputType.TYPE_CLASS_TEXT
            setBackground(glass(0x12FFFFFF, 0x2BFFFFFF, 12))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setSingleLine()
        }
        root.addView(addressField)

        root.addView(TextView(this).apply {
            text = getString(R.string.power_queue_label).uppercase()
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(0xFF8A8A8E.toInt())
            setPadding(0, dp(16), 0, dp(6))
        })
        queueField = EditText(this).apply {
            hint = "6.2"
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6E6E73.toInt())
            inputType = InputType.TYPE_CLASS_TEXT
            setBackground(glass(0x12FFFFFF, 0x2BFFFFFF, 12))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setSingleLine()
        }
        root.addView(queueField)

        root.addView(TextView(this).apply {
            text = getString(R.string.power_config_note)
            textSize = 11f
            setTextColor(0xFF6E6E73.toInt())
            setPadding(0, dp(10), 0, 0)
            setLineSpacing(dp(1).toFloat(), 1f)
        })

        root.addView(Button(this).apply {
            text = getString(R.string.power_locate)
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackground(glass(0x14FFFFFF, 0x33FFFFFF, 16))
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { detectLocation() }
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        root.addView(Button(this).apply {
            text = getString(R.string.power_save)
            textSize = 15f
            setTextColor(Color.BLACK)
            setBackground(glass(0xFFF2F2F7.toInt(), 0xFFF2F2F7.toInt(), 16))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { save() }
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(20) })

        root.addView(TextView(this).apply {
            text = getString(R.string.section_language).uppercase()
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(0xFF8A8A8E.toInt())
            setPadding(0, dp(26), 0, dp(6))
        })
        val langGroup = RadioGroup(this).apply { orientation = LinearLayout.HORIZONTAL }
        val current = Lang.code(this)
        listOf(Lang.UK to R.string.lang_ua, Lang.RU to R.string.lang_ru, Lang.SYSTEM to R.string.lang_system)
            .forEach { (code, labelRes) ->
                langGroup.addView(RadioButton(this).apply {
                    text = getString(labelRes)
                    tag = code
                    textSize = 13f
                    setTextColor(Color.WHITE)
                    id = View.generateViewId()
                    isChecked = code == current
                })
            }
        langGroup.setOnCheckedChangeListener { group, checkedId ->
            val code = group.findViewById<RadioButton>(checkedId)?.tag as? String ?: return@setOnCheckedChangeListener
            if (code == Lang.code(this)) return@setOnCheckedChangeListener
            Lang.set(this, code)
            PowerWidgetUi.refreshAll(this)
            recreate()
        }
        root.addView(langGroup)

        root.addView(TextView(this).apply {
            text = getString(R.string.power_widget_hint)
            textSize = 11f
            setTextColor(0xFF6E6E73.toInt())
            setPadding(0, dp(20), 0, 0)
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        return scroll
    }

    private fun loadSaved() {
        addressField.setText(Prefs.address(this))
        queueField.setText(Prefs.queue(this))
        city = Prefs.sp(this).getString(Prefs.POWER_CITY, "").orEmpty()
        street = Prefs.sp(this).getString(Prefs.POWER_STREET, "").orEmpty()
        house = Prefs.sp(this).getString(Prefs.POWER_HOUSE, "").orEmpty()
    }

    private fun detectLocation() {
        if (!Locator.hasPermission(this)) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                45
            )
            return
        }
        statusView.text = getString(R.string.power_detecting)
        Locator.request(this) { location ->
            if (location == null) {
                runOnUiThread { statusView.text = getString(R.string.location_none) }
                return@request
            }
            Thread {
                val address = Geo.reverseGeocode(location.latitude, location.longitude)
                val found = address?.let { PowerDb.lookup(this, it.city, it.street, it.house) }
                runOnUiThread {
                    if (address == null) {
                        statusView.text = getString(R.string.location_none)
                        return@runOnUiThread
                    }
                    city = address.city
                    street = address.street
                    house = address.house
                    addressField.setText(address.display)
                    if (found != null) {
                        queueField.setText(found.first)
                        val note = if (found.second) "" else " \u2014 " + getString(R.string.power_queue_guess)
                        statusView.text = address.display + "\n" +
                            getString(R.string.power_queue_label) + " " + found.first + note
                    } else {
                        val all = PowerDb.queuesForStreet(this, address.city, address.street)
                        statusView.text = if (all.isEmpty()) {
                            getString(R.string.power_queue_not_found)
                        } else {
                            getString(R.string.power_queues_for_street, all.joinToString(", "))
                        }
                    }
                }
            }.start()
        }
    }

    private fun save() {
        val address = addressField.text.toString().trim()
        val queue = queueField.text.toString().trim()
        if (queue.isEmpty()) {
            Toast.makeText(this, getString(R.string.power_queue_not_found), Toast.LENGTH_SHORT).show()
            return
        }
        Prefs.sp(this).edit()
            .putString(Prefs.POWER_ADDRESS, address)
            .putString(Prefs.POWER_CITY, city)
            .putString(Prefs.POWER_STREET, street)
            .putString(Prefs.POWER_HOUSE, house)
            .putString(Prefs.POWER_QUEUE, queue)
            .apply()

        PowerWidgetUi.refreshAll(this)
        PowerRefresh.refreshIfStale(this, force = true)

        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }
        Toast.makeText(this, getString(R.string.power_saved), Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 45) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) detectLocation()
            else statusView.text = getString(R.string.location_none)
        }
    }
}
