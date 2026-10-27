package com.example.cargo.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.net.toUri
import androidx.recyclerview.widget.RecyclerView
import com.example.cargo.R
import com.example.cargo.ui.Model.Car

//RecyclerView
class CarAdapter(private var cars: List<Car> = emptyList(), private val onCarClick: (Car) -> Unit) :
    RecyclerView.Adapter<CarAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val brand: TextView = view.findViewById(R.id.carBrand)
        val model: TextView = view.findViewById(R.id.carModel)
        val carImage : ImageView = view.findViewById(R.id.carImage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_car, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val car = cars[position]
        holder.brand.text = car.brand.uppercase()
        holder.model.text = car.model
        holder.carImage.setImageURI(car.image.toUri())
        holder.itemView.setOnClickListener { onCarClick(car) }

    }

    override fun getItemCount() = cars.size

    fun submit(newCars: List<Car>) {
        cars = newCars
        notifyDataSetChanged()
    }
}