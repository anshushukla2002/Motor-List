package com.hl.motorlist

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class MotorAdapter(private val motorList: List<Motor>) :
    RecyclerView.Adapter<MotorAdapter.MotorViewHolder>() {

    private var listener: MotorEventListener? = null

    interface MotorEventListener {
        fun onMotorDeleted(position: Int)
        fun onMotorClicked(motor: Motor)
    }

    fun setMotorEventListener(listener: MotorEventListener) {
        this.listener = listener
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MotorViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_motor_card, parent, false)
        return MotorViewHolder(view)
    }

    override fun onBindViewHolder(holder: MotorViewHolder, position: Int) {
        val motor = motorList[position]

        holder.tvMotorDescription.text = motor.description
        holder.tvMotorTagNo.text = "Tag: ${motor.tagNo}"
        holder.tvMotorKW.text = "${motor.kw} KW" // Binding the new KW field

        holder.itemView.setOnClickListener {
            listener?.onMotorClicked(motor)
        }

        holder.itemView.setOnLongClickListener {
            listener?.onMotorDeleted(position)
            true
        }
    }

    override fun getItemCount(): Int = motorList.size

    class MotorViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMotorDescription: TextView = view.findViewById(R.id.tvMotorDescription)
        val tvMotorTagNo: TextView = view.findViewById(R.id.tvMotorTagNo)
        val tvMotorKW: TextView = view.findViewById(R.id.tvMotorKW) // New ID
    }
}