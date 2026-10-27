package com.example.cargo

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.activity.CameraActivity
import com.example.cargo.ui.activity.LoginActivity
import com.example.cargo.ui.fragment.HomeFragment
import com.example.cargo.ui.fragment.ProfileFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Only add on first launch; the system restores it after rotation
        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                replace(R.id.fragmentContainer, HomeFragment.newInstance())
            }
        }

        binding.photoButton.setOnClickListener { goToCamera() }
        binding.profileButton.setOnClickListener { goToProfile() }
        binding.garageButton.setOnClickListener { gotoHome() }
    }

    fun gotoHome() {
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, HomeFragment.newInstance())
            addToBackStack(null)
        }
    }

    fun goToCamera() {
        startActivity(Intent(this, CameraActivity::class.java))
    }

    fun goToProfile() {
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, ProfileFragment.newInstance())
            addToBackStack(null)
        }
    }

    fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}