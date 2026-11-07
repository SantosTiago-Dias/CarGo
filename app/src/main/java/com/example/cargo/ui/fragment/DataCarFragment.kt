package com.example.cargo.ui.fragment

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.example.cargo.R
import com.example.cargo.ui.database.CarDBHelper
import java.io.File

private const val ARG_CAR_ID = "carID"

class DataCarFragment : Fragment(R.layout.fragment_data_car) {

    companion object {
        @JvmStatic
        fun newInstance(idCar: Int) = DataCarFragment().apply {
            arguments = bundleOf(ARG_CAR_ID to idCar)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = requireArguments()
        if (args.containsKey(ARG_CAR_ID)) {
            val carId = args.getInt(ARG_CAR_ID)

            val car = CarDBHelper(requireContext()).getCarById(carId)
            if (car != null) {
                view.findViewById<TextView>(R.id.carModel).text = "${car.brand} ${car.model}"
                view.findViewById<TextView>(R.id.carMakeYear).text = car.range_year
                view.findViewById<TextView>(R.id.carPower).text = car.power.toString()
                view.findViewById<TextView>(R.id.carEngine).text = car.engine
                view.findViewById<TextView>(R.id.carColor).text = car.color
                view.findViewById<TextView>(R.id.carModificationsVisible).text = car.modifications_visible
                view.findViewById<TextView>(R.id.carModificationsStatus).text = car.modification_status
                view.findViewById<ImageView>(R.id.carImage).setImageURI(Uri.fromFile(File(car.image)))
                view.findViewById<TextView>(R.id.sightingPlace).text = car.city
                view.findViewById<TextView>(R.id.sightingTime).text = car.found_date
                view.findViewById<ImageView>(R.id.sightingImage).setImageURI(car.image.toUri())
                view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
            }
        }
    }
}