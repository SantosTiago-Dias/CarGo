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
import com.example.cargo.ui.Model.CarGroup
import com.example.cargo.ui.Model.groupByCar
import androidx.core.widget.doAfterTextChanged
import com.example.cargo.ui.Model.isRareOrBetter
import com.example.cargo.ui.adapter.XpUpdater
import com.example.cargo.ui.adapter.CarAdapter
import com.example.cargo.ui.data.AuthRepository
import com.example.cargo.ui.database.CarDBHelper

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: AuthRepository
    private lateinit var carDB: CarDBHelper
    private lateinit var adapter: CarAdapter
    private var allGroups: List<CarGroup> = emptyList()
    private var sortByRarity = false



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

        binding.searchInput.doAfterTextChanged { showCars() }
        binding.btnRecent.setOnClickListener {
            sortByRarity = !sortByRarity
            binding.btnRecent.setText(if (sortByRarity) R.string.sort_rarity else R.string.recent)
            showCars()
        }
    }

    override fun onResume() {
        super.onResume()
        val player = auth.getCurrentUser()
        binding.username.text = player?.username ?: ""
        // Was hardcoded to "5 / 12" in the layout
        val progress = player?.progress ?: 0
        binding.progressCount.text = "$progress / ${XpUpdater.XP_PER_LEVEL}"
        binding.levelProgress.max = XpUpdater.XP_PER_LEVEL
        binding.levelProgress.progress = progress
        refreshCars()
    }

    private fun refreshCars() {
        // The same car found in several places is one entry of the collection
        allGroups = carDB.getAllCars().groupByCar()
        binding.carsFound.text = allGroups.size.toString()
        // EPIC and LEGENDARY are rarer than RARE, so they count too
        binding.rareCars.text = allGroups.count { it.latest.rarity.isRareOrBetter() }.toString()
        showCars()
    }

    /** Applies the search text and the sort order, and shows a message when the list is empty. */
    private fun showCars() {
        val query = binding.searchInput.text.toString().trim()
        val filtered = allGroups.filter {
            query.isEmpty() || "${it.latest.brand} ${it.latest.model}".contains(query, ignoreCase = true)
        }
        // allGroups is already newest first; rarity sort keeps that order inside each tier
        val shown = if (sortByRarity) filtered.sortedByDescending { it.latest.rarity } else filtered
        adapter.submit(shown)
        binding.emptyGarage.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        binding.emptyGarage.setText(if (allGroups.isEmpty()) R.string.garage_empty else R.string.garage_no_results)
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