package com.nova.vpn

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(13, 10, 28)
    private val accentColor = Color.rgb(155, 103, 255)
    private val mutedColor = Color.rgb(177, 168, 201)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility = 0
        setContentView(createScreen())
    }

    private fun createScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(34), dp(24), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(backgroundColor, Color.rgb(29, 15, 54), backgroundColor)
            )
        }

        val brand = text("NOVA VPN", 30f, Color.WHITE, true).apply {
            letterSpacing = 0.12f
        }
        root.addView(brand, matchWrap())

        root.addView(text("PRIVATE CONNECTION", 11f, accentColor, true).apply {
            letterSpacing = 0.18f
        }, margins(top = 8, bottom = 42))

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(26), dp(20), dp(26))
            background = rounded(Color.rgb(35, 25, 59), 24)
        }

        statusCard.addView(text("●", 30f, Color.rgb(255, 190, 90), true))
        statusCard.addView(text("VPN НЕ ПОДКЛЮЧЁН", 16f, Color.WHITE, true).apply {
            letterSpacing = 0.06f
        }, margins(top = 12))
        statusCard.addView(text("VPN-движок ещё не интегрирован", 13f, mutedColor), margins(top = 8))
        root.addView(statusCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val connect = TextView(this).apply {
            text = "ПОДКЛЮЧИТЬ"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            alpha = 0.55f
            background = rounded(accentColor, 18)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            isEnabled = false
        }
        root.addView(connect, margins(top = 28))

        root.addView(text(
            "Это стартовая версия интерфейса. Кнопка подключения отключена: сначала нужно встроить и проверить VPN-ядро, чтобы приложение не показывало фиктивное подключение.",
            12f,
            mutedColor
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
        }, margins(top = 22))

        val spacer = View(this)
        root.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))
        root.addView(text("NOVA VPN  •  ANDROID", 10f, mutedColor, true).apply {
            letterSpacing = 0.12f
        }, margins(top = 24))

        return root
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun margins(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
