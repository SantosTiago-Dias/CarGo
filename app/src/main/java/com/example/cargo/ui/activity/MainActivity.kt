package com.example.cargo

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.Fragment.DataCarFragment
import com.example.cargo.ui.activity.CameraActivity
import com.example.cargo.ui.activity.LoginActivity
import com.example.cargo.ui.adapter.CarAdapter
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper

//TODO: Separar a main activity do menu
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth = AuthRepository()
    private lateinit var carDB: CarDBHelper

    private lateinit var numberCar: TextView
    private lateinit var photoButton: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        carDB = CarDBHelper(this)
        numberCar = findViewById(R.id.CarsFound)
        photoButton = findViewById(R.id.Photo)

        photoButton.setOnClickListener {
            gotoCamera()
        }
    }



    override fun onStart() {
        super.onStart()
        val user = auth.getCurrentUser()
        if (user == null) {
            goToLogin()
            return
        }
        binding.username.text = user.email.toString()

        refreshCars()
    }

    override fun onDestroy() {
        carDB.close()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        refreshCars()
    }


    private fun refreshCars() {
        val adapter = CarAdapter { car ->
            supportFragmentManager.commit {
                replace(R.id.fragmentContainer, DataCarFragment.newInstance(car.id))
                addToBackStack(null)
            }
        }
        findViewById<RecyclerView>(R.id.carsRecycler).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 2)
            this.adapter = adapter
        }

        val cars = CarDBHelper(this).getAllCars()
        numberCar.text = cars.size.toString()
        adapter.submit(cars)
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    fun gotoCamera() {
        startActivity(Intent(this, CameraActivity::class.java))
    }


}