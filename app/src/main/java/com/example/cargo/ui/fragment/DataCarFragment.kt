package com.example.cargo.ui.fragment

import com.example.cargo.ui.Model.modificationStatusLabel
import com.example.cargo.ui.Model.label
import android.os.Bundle
import java.text.SimpleDateFormat
import java.util.Locale
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.example.cargo.R
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.Model.groupKey
import com.example.cargo.ui.adapter.loadThumbnail
import com.example.cargo.ui.database.CarDBHelper

private const val ARG_CAR_ID = "carID"

class DataCarFragment : Fragment(R.layout.fragment_data_car) {

    companion object {
        @JvmStatic
        fun newInstance(idCar: Int) = DataCarFragment().apply {
            arguments = bundleOf(ARG_CAR_ID to idCar)
        }
    }

    /** "2026-11-28 10:34:32" (stored) -> "28/11/2026 10:34" (shown). */
    private fun formatDate(stored: String?): String {
        if (stored.isNullOrBlank()) return ""
        return try {
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).parse(stored) ?: return stored
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(date)
        } catch (e: java.text.ParseException) {
            stored
        }
    }

    private fun showSightings(view: View, sightings: List<Car>) {
        view.findViewById<TextView>(R.id.sightingCount).text =
            if (sightings.size == 1) "1 avistamento" else "${sightings.size} avistamentos"

        val list = view.findViewById<LinearLayout>(R.id.sightingsList)
        list.removeAllViews()
        val inflater = LayoutInflater.from(view.context)
        sightings.forEachIndexed { index, sighting ->
            val row = inflater.inflate(R.layout.item_sighting, list, false)
            row.findViewById<ImageView>(R.id.sightingImage).setImageBitmap(loadThumbnail(sighting.image, 200))
            row.findViewById<TextView>(R.id.sightingPlace).text =
                listOf(sighting.city, sighting.country)
                    .filter { !it.isNullOrBlank() && it != "N/A" }
                    .joinToString(", ")
                    .ifEmpty { "Local desconhecido" }
            row.findViewById<TextView>(R.id.sightingTime).text = formatDate(sighting.found_date)
            // The list is newest first, so the last row is the first time it was found
            row.findViewById<View>(R.id.sightingFirst).visibility =
                if (index == sightings.lastIndex) View.VISIBLE else View.GONE
            list.addView(row)
        }
    }


    /** "N/A" (unknown) is shown as a dash instead of English text. */
    private fun String?.orDash() = if (isNullOrBlank() || this == "N/A") "—" else this

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Back must work even if the car couldn't be loaded
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }

        val args = requireArguments()
        if (args.containsKey(ARG_CAR_ID)) {
            val carId = args.getInt(ARG_CAR_ID)

            val carDB = CarDBHelper(requireContext())
            val car = carDB.getCarById(carId)
            if (car != null) {
                // Every time this same car (make + model) was found, newest first
                val sightings = carDB.getAllCars().filter { it.groupKey == car.groupKey }
                showSightings(view, sightings.ifEmpty { listOf(car) })

                view.findViewById<TextView>(R.id.carModel).text = "${car.brand} ${car.model}"
                view.findViewById<TextView>(R.id.carMakeYear).text = car.range_year.orDash()
                view.findViewById<TextView>(R.id.carPower).text = car.power?.takeIf { it > 0 }?.toString() ?: "—"
                view.findViewById<TextView>(R.id.carEngine).text = car.engine.orDash()
                view.findViewById<TextView>(R.id.carColor).text = car.color.orDash()?.replaceFirstChar { it.uppercase() }
                view.findViewById<TextView>(R.id.carModificationsVisible).text = car.modifications_visible.orDash()
                view.findViewById<TextView>(R.id.carModificationsStatus).text = modificationStatusLabel(car.modification_status)
                view.findViewById<TextView>(R.id.rarityBadge).text = car.rarity.label
                view.findViewById<ImageView>(R.id.carImage).setImageBitmap(loadThumbnail(car.image, 1080))
            }
        }
    }
}