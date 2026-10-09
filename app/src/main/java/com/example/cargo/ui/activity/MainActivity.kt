package com.example.cargo

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.cargo.databinding.ActivityMainBinding
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.activity.LoginActivity
import com.example.cargo.ui.activity.RegisterActivity
import com.example.cargo.ui.activity.randomCar
import com.example.cargo.ui.adapter.CarAdapter
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth = AuthRepository()
    private lateinit var addCar: Button
    private lateinit var carDB: CarDBHelper

    private lateinit var numberCar: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        carDB = CarDBHelper(this)
        numberCar = findViewById(R.id.CarsFound)

        //TODO:REMOVE AFTER
        addCar = findViewById(R.id.btnAddCar)
        addCar.setOnClickListener {
            addRandomCar()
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
    private fun addRandomCar() {
        val result = carDB.insertCar(randomCar())
        if (result != -1L) {
            refreshCars()
        } else {
            Toast.makeText(this, "Erro ao guardar o carro", Toast.LENGTH_SHORT).show()
        }
    }



    private fun refreshCars() {
        val adapter = CarAdapter()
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

}