package com.example.ui.glass

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.R
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

class SecondLiquidGlassActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_second_liquid_glass)

        val rootContainer = findViewById<View>(R.id.rootContainer)
        val blurTarget = findViewById<BlurTarget>(R.id.blurTarget)
        val scrollContent = findViewById<ScrollView>(R.id.scrollContent)
        val scrollContainer = findViewById<LinearLayout>(R.id.scrollItemsContainer)
        val glassOverlayContainer = findViewById<View>(R.id.glassOverlayContainer)

        val miniPlayerGlass = findViewById<BlurView>(R.id.miniPlayerGlass)
        val tabBarGlass = findViewById<BlurView>(R.id.tabBarGlass)
        val searchCircleGlass = findViewById<BlurView>(R.id.searchCircleGlass)

        val artworkView = findViewById<View>(R.id.miniPlayerArtwork)
        artworkView.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFFFF4D6D.toInt(), 0xFF7B2CBF.toInt(), 0xFF3A86FF.toInt())
        ).apply {
            cornerRadius = dp(10f)
        }

        val windowBg = window.decorView.background
        miniPlayerGlass.setupLiquidGlass(
            blurTarget = blurTarget,
            backgroundRes = R.drawable.glass_pill,
            radius = 24f,
            windowBackground = windowBg,
            isCircle = false
        )
        tabBarGlass.setupLiquidGlass(
            blurTarget = blurTarget,
            backgroundRes = R.drawable.glass_pill,
            radius = 24f,
            windowBackground = windowBg,
            isCircle = false
        )
        searchCircleGlass.setupLiquidGlass(
            blurTarget = blurTarget,
            backgroundRes = R.drawable.glass_circle,
            radius = 24f,
            windowBackground = windowBg,
            isCircle = true
        )

        val baseSidePad = dpInt(16f)
        val baseTopPad = dpInt(16f)
        val baseBottomScrollPad = dpInt(196f)
        val baseOverlayBottomPad = dpInt(16f)

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scrollContainer.updatePadding(
                left = baseSidePad + bars.left,
                top = baseTopPad + bars.top,
                right = baseSidePad + bars.right,
                bottom = baseBottomScrollPad + bars.bottom
            )
            glassOverlayContainer.updatePadding(
                left = baseSidePad + bars.left,
                right = baseSidePad + bars.right,
                bottom = baseOverlayBottomPad + bars.bottom
            )
            insets
        }

        populateVibrantScrollItems(scrollContainer)
        scrollContent.clipToPadding = false

        val tabs = listOf(
            findViewById<TextView>(R.id.tabHome),
            findViewById<TextView>(R.id.tabBrowse),
            findViewById<TextView>(R.id.tabLibrary)
        )
        tabs.forEachIndexed { selectedIndex, tabView ->
            tabView.setOnClickListener {
                tabs.forEachIndexed { index, view ->
                    if (index == selectedIndex) {
                        view.setBackgroundResource(R.drawable.tab_indicator)
                        view.setTextColor(Color.WHITE)
                    } else {
                        view.background = null
                        view.setTextColor(0xCCFFFFFF.toInt())
                    }
                }
            }
        }

        var isPlaying = false
        val playBtn = findViewById<ImageButton>(R.id.miniPlayerPlayBtn)
        playBtn.setOnClickListener {
            isPlaying = !isPlaying
            playBtn.setImageResource(
                if (isPlaying) android.R.drawable.ic_media_pause
                else android.R.drawable.ic_media_play
            )
        }
        findViewById<ImageButton>(R.id.searchCircleBtn).setOnClickListener {
            scrollContent.smoothScrollTo(0, 0)
        }
    }

    private fun populateVibrantScrollItems(container: LinearLayout) {
        val palettes = listOf(
            intArrayOf(0xFFFF3CAC.toInt(), 0xFF784BA0.toInt(), 0xFF2B86C5.toInt()),
            intArrayOf(0xFF00F5D4.toInt(), 0xFF00BBF9.toInt(), 0xFF6930C3.toInt()),
            intArrayOf(0xFFFF9F1C.toInt(), 0xFFFFBF69.toInt(), 0xFFE71D36.toInt()),
            intArrayOf(0xFF4361EE.toInt(), 0xFF7209B7.toInt(), 0xFFF72585.toInt()),
            intArrayOf(0xFF06D6A0.toInt(), 0xFF118AB2.toInt(), 0xFF073B4C.toInt()),
            intArrayOf(0xFFFB5607.toInt(), 0xFFFF006E.toInt(), 0xFF8338EC.toInt())
        )
        val marginBottom = dpInt(14f)
        val cardRadius = dp(24f)
        val pad = dpInt(20f)

        for (i in 0 until 18) {
            val colors = palettes[i % palettes.size]
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    colors
                ).apply {
                    cornerRadius = cardRadius
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dpInt(124f)
                ).apply {
                    bottomMargin = marginBottom
                }
            }

            val title = TextView(this).apply {
                text = "Ambient Session #${i + 1}"
                setTextColor(Color.WHITE)
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val sub = TextView(this).apply {
                text = "Scroll beneath the frosted glass bars"
                setTextColor(0xE6FFFFFF.toInt())
                textSize = 13f
            }
            card.addView(title)
            card.addView(sub)
            container.addView(card)
        }
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun dpInt(value: Float): Int = dp(value).toInt()
}
