package com.example.cargo.ui.adapter

import com.example.cargo.ui.Model.label
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cargo.R
import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.CarGroup

//RecyclerView
/** One card per car model; the card shows the newest photo and how many times it was found. */
class CarAdapter(private var cars: List<CarGroup> = emptyList(), private val onCarClick: (Car) -> Unit) :
    RecyclerView.Adapter<CarAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val brand: TextView = view.findViewById(R.id.carBrand)
        val model: TextView = view.findViewById(R.id.carModel)
        val carImage : ImageView = view.findViewById(R.id.carImage)
        val rarity: TextView = view.findViewById(R.id.carRarity)
        val spots: TextView = view.findViewById(R.id.carSpots)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_car, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val group = cars[position]
        val car = group.latest
        holder.brand.text = car.brand.uppercase()
        holder.model.text = car.model
        holder.carImage.setImageBitmap(loadThumbnail(car.image, 400))
        holder.rarity.text = car.rarity.label.uppercase()
        holder.spots.text = if (group.count == 1) "1 avistamento" else "${group.count} avistamentos"
        holder.itemView.setOnClickListener { onCarClick(car) }

    }

    override fun getItemCount() = cars.size

    fun submit(newCars: List<CarGroup>) {
        cars = newCars
        notifyDataSetChanged()
    }
}