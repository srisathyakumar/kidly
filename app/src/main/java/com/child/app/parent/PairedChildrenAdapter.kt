package com.child.app.parent

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R

class PairedChildrenAdapter(
    private val list: List<Pair<String, String>> // childId , childName
) : RecyclerView.Adapter<PairedChildrenAdapter.ViewHolder>() {

    class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val txtName: TextView = v.findViewById(R.id.txtPrimary)
        val txtAvatar: TextView = v.findViewById(R.id.txtIconLetter)
        val imgChevron: View = v.findViewById(R.id.imgChevron)
        
        init {
            v.findViewById<View>(R.id.txtIconLetter).visibility = View.VISIBLE
            v.findViewById<View>(R.id.imgChevron).visibility = View.VISIBLE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_standard_card, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val (childId, childName) = list[position]

        holder.txtName.text = childName
        holder.txtAvatar.text = childName.take(1).uppercase()

        holder.itemView.setOnClickListener {
            val context = holder.itemView.context
            val intent = Intent(context, ChildControlActivity::class.java).apply {
                putExtra("childUid", childId)
            }
            context.startActivity(intent)
        }
    }

    override fun getItemCount(): Int = list.size
}