package com.example.cargo.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.recyclerview.widget.GridLayoutManager
import com.example.cargo.R
import com.example.cargo.databinding.FragmentHomeBinding
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.adapter.CarAdapter
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: AuthRepository
    private lateinit var carDB: CarDBHelper
    private lateinit var adapter: CarAdapter



    override fun onCreateView(inflater: LayoutInflater,container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = AuthRepository(requireContext())
        carDB = CarDBHelper(requireContext())


        adapter = CarAdapter { car ->
            parentFragmentManager.commit {
                replace(R.id.fragmentContainer, DataCarFragment.newInstance(car.id))
                addToBackStack(null)
            }
        }

        binding.carsRecycler.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = this@HomeFragment.adapter
        }
    }

    override fun onResume() {
        super.onResume()
        binding.username.text = auth.getCurrentUser()?.username ?: "N/A"
        refreshCars()
    }

    private fun refreshCars() {
        val cars = carDB.getAllCars()
        binding.carsFound.text = cars.size.toString()
        binding.rareCars.text = cars.count{ it.rarity == Tier.RARE }.toString()
        adapter.submit(cars)
    }

    override fun onDestroyView() {
        carDB.close()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance() = HomeFragment()
    }
}