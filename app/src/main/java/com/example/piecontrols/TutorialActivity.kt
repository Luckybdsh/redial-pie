package com.example.piecontrols

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class TutorialActivity : Activity() {

    private data class TutorialStep(
        val emoji: String,
        val title: String,
        val description: String
    )

    private val steps = listOf(
        TutorialStep(
            emoji = "🥧",
            title = "Welcome to Pie Controls",
            description = "Navigate your phone faster with a sleek, customizable pie menu right from the edge of your screen."
        ),
        TutorialStep(
            emoji = "🔐",
            title = "Grant Permissions",
            description = "To work across all apps, enable the Accessibility Service and Draw Over Other Apps permission on the main screen."
        ),
        TutorialStep(
            emoji = "🎨",
            title = "Customize Your Style",
            description = "Pick from Glass, Neon, or Solid themes, adjust trigger size, and swipe inward from the edge anytime to open the pie."
        )
    )

    private var currentStep = 0

    private lateinit var emojiView: TextView
    private lateinit var titleView: TextView
    private lateinit var descView: TextView
    private lateinit var dotsContainer: LinearLayout
    private lateinit var nextButton: Button
    private lateinit var skipButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(64, 96, 64, 64)
        }

        // Top Skip Button
        skipButton = Button(this).apply {
            text = "Skip"
            setTextColor(Color.parseColor("#AAAAAA"))
            setBackgroundColor(Color.TRANSPARENT)
            textSize = 15f
            setOnClickListener { finishTutorial() }
        }
        val skipParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.END
        }
        root.addView(skipButton, skipParams)

        // Center Content Container
        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val contentParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )

        emojiView = TextView(this).apply {
            textSize = 72f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        titleView = TextView(this).apply {
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }

        descView = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#CCCCCC"))
            gravity = Gravity.CENTER
            setLineSpacing(10f, 1f)
        }

        contentLayout.addView(emojiView)
        contentLayout.addView(titleView)
        contentLayout.addView(descView)
        root.addView(contentLayout, contentParams)

        // Step Indicator Dots
        dotsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 48)
        }
        root.addView(dotsContainer)

        // Bottom Next / Get Started Button
        nextButton = Button(this).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#6200EE"))
                cornerRadius = 32f
            }
            setPadding(48, 32, 48, 32)
            setOnClickListener {
                if (currentStep < steps.lastIndex) {
                    currentStep++
                    updateUI()
                } else {
                    finishTutorial()
                }
            }
        }
        val nextParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        root.addView(nextButton, nextParams)

        setContentView(root)
        updateUI()
    }

    private fun updateUI() {
        val step = steps[currentStep]
        emojiView.text = step.emoji
        titleView.text = step.title
        descView.text = step.description

        nextButton.text = if (currentStep == steps.lastIndex) "Get Started" else "Next"
        skipButton.visibility = if (currentStep == steps.lastIndex) View.INVISIBLE else View.VISIBLE

        // Update dots
        dotsContainer.removeAllViews()
        for (i in steps.indices) {
            val dot = View(this).apply {
                val size = if (i == currentStep) 24 else 16
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(12, 0, 12, 0)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(
                        if (i == currentStep) Color.parseColor("#BB86FC")
                        else Color.parseColor("#444444")
                    )
                }
            }
            dotsContainer.addView(dot)
        }
    }

    private fun finishTutorial() {
        val prefs = getSharedPreferences("pie_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("tutorial_done", true).apply()
        finish()
    }
}
