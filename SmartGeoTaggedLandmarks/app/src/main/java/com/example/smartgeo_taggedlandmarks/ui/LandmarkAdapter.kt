package com.example.smartgeo_taggedlandmarks.ui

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
import java.util.Locale

class LandmarkAdapter(
    private val onVisitClick: ((LandmarkEntity) -> Unit)? = null
) : ListAdapter<LandmarkEntity, LandmarkAdapter.LandmarkViewHolder>(
    LandmarkDiffCallback()
) {

    companion object {
        private const val IMAGE_BASE_URL =
            "https://labs.anontech.info/cse489/exm3/"
    }

    // Holds the views of an individual landmark
    class LandmarkViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val image: ImageView =
            itemView.findViewById(R.id.landmark_image)

        val title: TextView =
            itemView.findViewById(R.id.landmark_title)

        val score: TextView =
            itemView.findViewById(R.id.landmark_score)

        val visitButton: Button =
            itemView.findViewById(R.id.btn_visit)
    }

    // Create individual landmark items
    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): LandmarkViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_landmark, parent, false)

        return LandmarkViewHolder(view)
    }

    // Display landmark information
    override fun onBindViewHolder(
        holder: LandmarkViewHolder,
        position: Int
    ) {

        val landmark = getItem(position)

        // Display title
        holder.title.text = landmark.title

        // Display score
        holder.score.text = String.format(
            Locale.getDefault(),
            "Score: %.2f",
            landmark.score
        )

        // Construct image URL
        val imageUrl = landmark.image
            ?.takeIf { it.isNotBlank() }
            ?.let {
                if (it.startsWith("https://") ||
                    it.startsWith("http://")
                ) {
                    it
                } else {
                    IMAGE_BASE_URL + it.trimStart('/')
                }
            }

        // Load and cache landmark image
        Glide.with(holder.itemView)
            .load(imageUrl)
            .placeholder(android.R.drawable.ic_menu_gallery)
            .error(android.R.drawable.ic_menu_gallery)
            .fallback(android.R.drawable.ic_menu_gallery)
            .diskCacheStrategy(DiskCacheStrategy.ALL)
            .into(holder.image)

        holder.image.contentDescription = landmark.title

        // Handle Visit button clicks
        holder.visitButton.isEnabled = onVisitClick != null

        holder.visitButton.setOnClickListener {
            onVisitClick?.invoke(landmark)
        }
    }

    // Efficiently update RecyclerView when data changes
    class LandmarkDiffCallback :
        DiffUtil.ItemCallback<LandmarkEntity>() {

        override fun areItemsTheSame(
            oldItem: LandmarkEntity,
            newItem: LandmarkEntity
        ): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
            oldItem: LandmarkEntity,
            newItem: LandmarkEntity
        ): Boolean {
            return oldItem == newItem
        }
    }
}