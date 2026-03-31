package com.child.app.child

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R

class MaliciousAppsAdapter(private val list: List<ScanItem>) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val TYPE_RISK = 0
        const val TYPE_RECORD = 1
    }

    sealed class ScanItem {
        data class Risk(val packageName: String, val riskScore: String, val status: String) : ScanItem()
        data class Record(val title: String, val summary: String, val time: String, val isScanning: Boolean = false) : ScanItem()
    }

    class RiskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgIcon: ImageView = view.findViewById(R.id.imgAppIcon)
        val txtLabel: TextView = view.findViewById(R.id.txtAppLabel)
        val txtPackage: TextView = view.findViewById(R.id.txtPackageName)
        val txtBadge: TextView = view.findViewById(R.id.txtRiskBadge)
        val btnAction: Button = view.findViewById(R.id.btnAction)
    }

    class RecordViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtTitle: TextView = view.findViewById(R.id.record_type_name)
        val txtSummary: TextView = view.findViewById(R.id.record_content)
        val txtTime: TextView = view.findViewById(R.id.record_time)
        val loadingSpinner: ProgressBar? = view.findViewById(R.id.loading_animation)
    }

    override fun getItemViewType(position: Int): Int {
        return when (list[position]) {
            is ScanItem.Risk -> TYPE_RISK
            is ScanItem.Record -> TYPE_RECORD
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_RISK) {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.app_item, parent, false)
            RiskViewHolder(view)
        } else {
            // We need a new layout for record items matching Image 3
            val view = LayoutInflater.from(parent.context).inflate(R.layout.scan_record_item, parent, false)
            RecordViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = list[position]
        if (holder is RiskViewHolder && item is ScanItem.Risk) {
            bindRisk(holder, item)
        } else if (holder is RecordViewHolder && item is ScanItem.Record) {
            bindRecord(holder, item)
        }
    }

    private fun bindRisk(holder: RiskViewHolder, item: ScanItem.Risk) {
        val pm = holder.itemView.context.packageManager
        holder.txtPackage.text = item.packageName
        holder.txtBadge.text = item.status
        
        if (item.status == "MALICIOUS") {
            holder.txtBadge.setTextColor(Color.parseColor("#E53935"))
            holder.txtBadge.setBackgroundResource(R.drawable.badge_red_subtle)
        } else {
            holder.txtBadge.setTextColor(Color.parseColor("#FB8C00"))
            holder.txtBadge.setBackgroundResource(R.drawable.badge_orange_subtle)
        }
        
        try {
            val appInfo = pm.getApplicationInfo(item.packageName, 0)
            holder.txtLabel.text = pm.getApplicationLabel(appInfo).toString()
            holder.imgIcon.setImageDrawable(pm.getApplicationIcon(appInfo))
        } catch (e: Exception) {
            holder.txtLabel.text = item.packageName
            holder.imgIcon.setImageResource(android.R.drawable.sym_def_app_icon)
        }
        
        holder.btnAction.setOnClickListener {
            val intent = Intent(Intent.ACTION_DELETE)
            intent.data = Uri.parse("package:${item.packageName}")
            holder.itemView.context.startActivity(intent)
        }
    }

    private fun bindRecord(holder: RecordViewHolder, item: ScanItem.Record) {
        holder.txtTitle.text = item.title
        holder.txtSummary.text = item.summary
        holder.txtTime.text = item.time
        holder.loadingSpinner?.visibility = if (item.isScanning) View.VISIBLE else View.GONE
    }

    override fun getItemCount() = list.size
}
