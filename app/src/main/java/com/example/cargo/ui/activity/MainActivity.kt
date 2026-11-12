package com.example.cargo

import android.content.Intent
import android.os.Bundle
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
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, fragment)
            addToBackStack(null)
        }
    }
}