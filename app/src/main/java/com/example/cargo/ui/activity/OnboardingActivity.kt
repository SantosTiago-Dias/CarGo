package com.example.cargo.ui.activity

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.cargo.R
import com.google.android.material.button.MaterialButton

/**
 * A few swipeable pages explaining the game, shown only the first time the app is opened.
 * LoginActivity sends the user here while [isDone] is false; finishing or skipping marks it done.
 */
class OnboardingActivity : AppCompatActivity() {

    private data class Page(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val text: Int)

    private val pages = listOf(
        Page(android.R.drawable.ic_menu_camera, R.string.onboarding_title_photo, R.string.onboarding_text_photo),
        Page(android.R.drawable.ic_menu_search, R.string.onboarding_title_ai, R.string.onboarding_text_ai),
        Page(android.R.drawable.btn_star_big_on, R.string.onboarding_title_xp, R.string.onboarding_text_xp),
        Page(R.drawable.ic_map, R.string.onboarding_title_map, R.string.onboarding_text_map),
    )

    private lateinit var pager: ViewPager2
    private lateinit var nextButton: MaterialButton
    private lateinit var dots: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)

        pager = findViewById(R.id.onboardingPager)
        nextButton = findViewById(R.id.onboardingNext)
        dots = findViewById(R.id.onboardingDots)

        pager.adapter = PageAdapter()
        buildDots()
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = showPosition(position)
        })
        showPosition(pager.currentItem)

        nextButton.setOnClickListener {
            if (pager.currentItem < pages.lastIndex) pager.currentItem += 1 else finishOnboarding()
        }
        findViewById<View>(R.id.onboardingSkip).setOnClickListener { finishOnboarding() }

        // Back goes to the previous page; on the first page it leaves the app as usual
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (pager.currentItem > 0) pager.currentItem -= 1 else finish()
            }
        })
    }

    private fun buildDots() {
        val size = (8 * resources.displayMetrics.density).toInt()
        repeat(pages.size) {
            dots.addView(View(this).apply {
                setBackgroundResource(R.drawable.bg_onboarding_dot)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = size / 2
                    marginEnd = size / 2
                }
            })
        }
    }

    private fun showPosition(position: Int) {
        for (i in 0 until dots.childCount) {
            dots.getChildAt(i).backgroundTintList =
                ColorStateList.valueOf(if (i == position) DOT_ACTIVE else DOT_INACTIVE)
        }
        nextButton.setText(if (position == pages.lastIndex) R.string.onboarding_start else R.string.onboarding_next)
    }

    private fun finishOnboarding() {
        markDone(this)
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private inner class PageAdapter : RecyclerView.Adapter<PageAdapter.Holder>() {
        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: ImageView = view.findViewById(R.id.onboardingIcon)
            val title: TextView = view.findViewById(R.id.onboardingTitle)
            val text: TextView = view.findViewById(R.id.onboardingText)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_onboarding_page, parent, false))

        override fun getItemCount() = pages.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val page = pages[position]
            holder.icon.setImageResource(page.icon)
            holder.title.setText(page.title)
            holder.text.setText(page.text)
        }
    }

    companion object {
        private const val PREFS = "onboarding"
        private const val KEY_DONE = "done"
        private val DOT_ACTIVE = "#B488FF".toColorInt()
        private val DOT_INACTIVE = "#3A2D55".toColorInt()

        fun isDone(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

        fun markDone(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_DONE, true) }
    }
}
