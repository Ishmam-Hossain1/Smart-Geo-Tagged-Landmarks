package com.example.smartgeo_taggedlandmarks.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.smartgeo_taggedlandmarks.R
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.database.DeletedLandmarkEntity
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class ManageLandmarkAdapter(
    private val onDeleteClick: (LandmarkEntity) -> Unit,
    private val onRestoreClick: (DeletedLandmarkEntity) -> Unit
) : ListAdapter<
        ManageLandmarkAdapter.Item,
        ManageLandmarkAdapter.ManageViewHolder
        >(ManageDiffCallback()) {

    companion object {

        private const val IMAGE_BASE_URL =
            "https://labs.anontech.info/cse489/exm3/"
    }

    private var actionsEnabled = true

    // =====================================
    // LANDMARK ITEM TYPES
    // =====================================

    sealed class Item {

        data class Active(
            val landmark: LandmarkEntity
        ) : Item()

        data class Deleted(
            val landmark: DeletedLandmarkEntity
        ) : Item()
    }

    // =====================================
    // VIEW HOLDER
    // =====================================

    class ManageViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val image: ImageView =
            itemView.findViewById(R.id.manage_landmark_image)

        val title: TextView =
            itemView.findViewById(R.id.manage_landmark_title)

        val score: TextView =
            itemView.findViewById(R.id.manage_landmark_score)

        val status: TextView =
            itemView.findViewById(R.id.manage_landmark_status)

        val deletedTime: TextView =
            itemView.findViewById(R.id.manage_landmark_deleted_time)

        val btnDelete: Button =
            itemView.findViewById(R.id.btn_delete_landmark)

        val btnRestore: Button =
            itemView.findViewById(R.id.btn_restore_landmark)
    }

    // =====================================
    // CREATE VIEW HOLDER
    // =====================================

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ManageViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(
                R.layout.item_manage_landmark,
                parent,
                false
            )

        return ManageViewHolder(view)
    }

    // =====================================
    // BIND LANDMARK DATA
    // =====================================

    override fun onBindViewHolder(
        holder: ManageViewHolder,
        position: Int
    ) {

        when (val item = getItem(position)) {

            is Item.Active -> {

                bindActiveLandmark(
                    holder,
                    item.landmark
                )
            }

            is Item.Deleted -> {

                bindDeletedLandmark(
                    holder,
                    item.landmark
                )
            }
        }
    }

    // =====================================
    // DISPLAY ACTIVE LANDMARK
    // =====================================

    private fun bindActiveLandmark(
        holder: ManageViewHolder,
        landmark: LandmarkEntity
    ) {

        // Display landmark title
        holder.title.text = landmark.title

        // Display landmark score
        holder.score.text = String.format(
            Locale.getDefault(),
            "Score: %.2f",
            landmark.score
        )

        holder.score.visibility = View.VISIBLE

        // Display active status
        holder.status.text = "Active"

        holder.status.setTextColor(
            Color.parseColor("#388E3C")
        )

        // Hide deletion time
        holder.deletedTime.visibility = View.GONE

        // Display delete button
        holder.btnDelete.visibility = View.VISIBLE
        holder.btnDelete.isEnabled = actionsEnabled

        // Hide restore button
        holder.btnRestore.visibility = View.GONE
        holder.btnRestore.setOnClickListener(null)

        // Construct image URL
        val imageUrl = landmark.image
            ?.takeIf { it.isNotBlank() }
            ?.let {

                if (
                    it.startsWith("https://") ||
                    it.startsWith("http://")
                ) {

                    it

                } else {

                    IMAGE_BASE_URL + it.trimStart('/')
                }
            }

        // Load landmark image
        Glide.with(holder.itemView)
            .load(imageUrl)
            .placeholder(android.R.drawable.ic_menu_gallery)
            .error(android.R.drawable.ic_menu_gallery)
            .fallback(android.R.drawable.ic_menu_gallery)
            .diskCacheStrategy(DiskCacheStrategy.ALL)
            .into(holder.image)

        holder.image.contentDescription = landmark.title

        // Handle delete button click
        holder.btnDelete.setOnClickListener {

            if (actionsEnabled) {

                onDeleteClick(landmark)
            }
        }
    }

    // =====================================
    // DISPLAY DELETED LANDMARK
    // =====================================

    private fun bindDeletedLandmark(
        holder: ManageViewHolder,
        landmark: DeletedLandmarkEntity
    ) {

        // Display landmark title
        holder.title.text = landmark.title

        // Hide score
        holder.score.visibility = View.GONE

        // Display deleted status
        holder.status.text = "Deleted"

        holder.status.setTextColor(
            Color.parseColor("#D32F2F")
        )

        // Format deletion date and time
        val formattedTime =
            DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM,
                DateFormat.SHORT
            ).format(
                Date(landmark.deletedAt)
            )

        holder.deletedTime.text =
            "Deleted: $formattedTime"

        holder.deletedTime.visibility = View.VISIBLE

        // Hide delete button
        holder.btnDelete.visibility = View.GONE
        holder.btnDelete.setOnClickListener(null)

        // Display restore button
        holder.btnRestore.visibility = View.VISIBLE
        holder.btnRestore.isEnabled = actionsEnabled

        // Clear previously loaded image
        Glide.with(holder.itemView)
            .clear(holder.image)

        // Display placeholder image
        holder.image.setImageResource(
            android.R.drawable.ic_menu_gallery
        )

        holder.image.contentDescription = landmark.title

        // Handle restore button click
        holder.btnRestore.setOnClickListener {

            if (actionsEnabled) {

                onRestoreClick(landmark)
            }
        }
    }

    // =====================================
    // SUBMIT ACTIVE LANDMARKS
    // =====================================

    fun submitActiveLandmarks(
        landmarks: List<LandmarkEntity>
    ) {

        val items = landmarks.map {

            Item.Active(it)
        }

        submitList(items)
    }

    // =====================================
    // SUBMIT DELETED LANDMARKS
    // =====================================

    fun submitDeletedLandmarks(
        landmarks: List<DeletedLandmarkEntity>
    ) {

        val items = landmarks.map {

            Item.Deleted(it)
        }

        submitList(items)
    }

    // =====================================
    // ENABLE OR DISABLE ACTION BUTTONS
    // =====================================

    fun setActionsEnabled(enabled: Boolean) {

        if (actionsEnabled == enabled) return

        actionsEnabled = enabled

        notifyItemRangeChanged(0, itemCount)
    }

    // =====================================
    // RECYCLE VIEWS
    // =====================================

    override fun onViewRecycled(
        holder: ManageViewHolder
    ) {

        Glide.with(holder.itemView)
            .clear(holder.image)

        holder.btnDelete.setOnClickListener(null)
        holder.btnRestore.setOnClickListener(null)

        super.onViewRecycled(holder)
    }

    // =====================================
    // DIFFUTIL
    // =====================================

    class ManageDiffCallback :
        DiffUtil.ItemCallback<Item>() {

        override fun areItemsTheSame(
            oldItem: Item,
            newItem: Item
        ): Boolean {

            return when {

                oldItem is Item.Active &&
                        newItem is Item.Active -> {

                    oldItem.landmark.id ==
                            newItem.landmark.id
                }

                oldItem is Item.Deleted &&
                        newItem is Item.Deleted -> {

                    oldItem.landmark.landmarkId ==
                            newItem.landmark.landmarkId
                }

                else -> false
            }
        }

        override fun areContentsTheSame(
            oldItem: Item,
            newItem: Item
        ): Boolean {

            return oldItem == newItem
        }
    }
}