package com.child.app.parent

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import java.util.Calendar

class AlertAdapter(private val alerts: List<AlertItem>) : RecyclerView.Adapter<AlertAdapter.AlertViewHolder>() {

    data class AlertItem(
        val type: String,
        val message: String,
        val timestamp: Long,
        val severity: String
    )

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_alert, parent, false)
        return AlertViewHolder(view)
    }

    override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
        val alert = alerts[position]
        holder.tvType.text = alert.type
        holder.tvMessage.text = alert.message
        
        val calendar = Calendar.getInstance().apply { timeInMillis = alert.timestamp }
        holder.tvTime.text = DateFormat.format("MMM dd, hh:mm a", calendar).toString()

        val severityColor = if (alert.severity == "High") 0xFFE53935.toInt() else 0xFFFF9800.toInt()
        val severityBg = if (alert.severity == "High") 0xFFFFEBEE.toInt() else 0xFFFFF3E0.toInt()
        
        holder.cardSeverity.setCardBackgroundColor(severityBg)
        holder.ivAlertIcon.setColorFilter(severityColor)
    }

    override fun getItemCount(): Int = alerts.size

    class AlertViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvType: TextView = view.findViewById(R.id.tvAlertType)
        val tvMessage: TextView = view.findViewById(R.id.tvAlertMessage)
        val tvTime: TextView = view.findViewById(R.id.tvAlertTime)
        val ivAlertIcon: ImageView = view.findViewById(R.id.ivAlertIcon)
        val cardSeverity: com.google.android.material.card.MaterialCardView = view.findViewById(R.id.cardSeverity)
    }
}
