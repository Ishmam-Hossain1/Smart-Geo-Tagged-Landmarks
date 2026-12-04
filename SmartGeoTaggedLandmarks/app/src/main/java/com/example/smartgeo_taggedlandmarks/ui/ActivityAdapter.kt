package com.example.smartgeo_taggedlandmarks.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.smartgeo_taggedlandmarks.R
import com.example.smartgeo_taggedlandmarks.database.VisitHistoryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActivityAdapter :
    ListAdapter<VisitHistoryEntity, ActivityAdapter.VisitViewHolder>(
        VisitDiffCallback()
    ) {

    // =====================================
    // VIEW HOLDER
    // =====================================

    class VisitViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val landmarkName: TextView =
            itemView.findViewById(
                R.id.visit_landmark_name
            )

        val visitTime: TextView =
            itemView.findViewById(
                R.id.visit_time
            )

        val visitDistance: TextView =
            itemView.findViewById(
                R.id.visit_distance
            )
    }

    // =====================================
    // CREATE VISIT ITEM
    // =====================================

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): VisitViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(
                R.layout.item_visit,
                parent,
                false
            )

        return VisitViewHolder(view)
    }

    // =====================================
    // DISPLAY VISIT INFORMATION
    // =====================================

    override fun onBindViewHolder(
        holder: VisitViewHolder,
        position: Int
    ) {

        val visit = getItem(position)

        // Display landmark name
        holder.landmarkName.text =
            visit.landmarkTitle

        // Format visit date and time
        val dateFormat = SimpleDateFormat(
            "dd MMM yyyy, hh:mm a",
            Locale.getDefault()
        )

        val formattedTime =
            dateFormat.format(
                Date(visit.visitTime)
            )

        holder.visitTime.text =
            "Visit Time: $formattedTime"

        // Display server-calculated distance
        holder.visitDistance.text =
            String.format(
                Locale.getDefault(),
                "Distance: %.2f metres",
                visit.distance
            )
    }

    // =====================================
    // EFFICIENT RECYCLERVIEW UPDATES
    // =====================================

    class VisitDiffCallback :
        DiffUtil.ItemCallback<VisitHistoryEntity>() {

        override fun areItemsTheSame(
            oldItem: VisitHistoryEntity,
            newItem: VisitHistoryEntity
        ): Boolean {

            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
            oldItem: VisitHistoryEntity,
            newItem: VisitHistoryEntity
        ): Boolean {

            return oldItem == newItem
        }
    }
}