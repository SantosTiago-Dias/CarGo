package com.example.cargo

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.activity.CameraActivity
import com.example.cargo.ui.fragment.HomeFragment
import com.example.cargo.ui.fragment.MapFragment
import com.example.cargo.ui.fragment.ProfileFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                replace(R.id.fragmentContainer, HomeFragment.newInstance())
            }
        }

        supportFragmentManager.addOnBackStackChangedListener { highlightCurrentTab() }
        highlightCurrentTab()

        binding.photoButton.setOnClickListener { goToCamera() }
        binding.profileButton.setOnClickListener { goToProfile() }
        binding.garageButton.setOnClickListener { gotoHome() }
        binding.mapButton.setOnClickListener { goToMap() }
    }

    fun gotoHome() = show(HomeFragment.newInstance())

    fun goToProfile() = show(ProfileFragment.newInstance())

    fun goToMap() = show(MapFragment.newInstance())

    fun goToCamera() {
        startActivity(Intent(this, CameraActivity::class.java))
    }

    // Same behaviour as before, without repeating the code for each tab
    private fun show(fragment: Fragment) {
        // Tapping the tab you're already on shouldn't stack another copy
        val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (current != null && current::class == fragment::class) return
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, fragment)
            addToBackStack(null)
        }
    }

    /** Colours the bottom-bar tab of the screen being shown (was hardcoded in the layout). */
    private fun highlightCurrentTab() {
        val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        val selected = when (current) {
            is MapFragment -> binding.mapButton
            is ProfileFragment -> binding.profileButton
            else -> binding.garageButton // Home and car details
        }
        listOf(binding.photoButton, binding.garageButton, binding.mapButton, binding.profileButton).forEach { tab ->
            val color = if (tab == selected) ACTIVE else INACTIVE
            (tab.getChildAt(0) as? ImageView)?.imageTintList = ColorStateList.valueOf(color)
            (tab.getChildAt(1) as? TextView)?.apply {
                setTextColor(color)
                setTypeface(null, if (tab == selected) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    companion object {
        private val ACTIVE = "#B488FF".toColorInt()
        private val INACTIVE = "#8A7FA3".toColorInt()
    }
}