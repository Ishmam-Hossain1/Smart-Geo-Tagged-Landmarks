package com.example.smartgeo_taggedlandmarks.ui

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.smartgeo_taggedlandmarks.R
import kotlinx.coroutines.launch

class ActivityFragment : Fragment(R.layout.fragment_activity) {

    private val visitViewModel: VisitViewModel by viewModels()

    // =====================================
    // INITIALIZE ACTIVITY SCREEN
    // =====================================

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {

        super.onViewCreated(view, savedInstanceState)

        // Initialize UI components
        val recyclerView =
            view.findViewById<RecyclerView>(
                R.id.recycler_activity
            )

        val textActivityCount =
            view.findViewById<TextView>(
                R.id.text_activity_count
            )

        val textActivityEmpty =
            view.findViewById<TextView>(
                R.id.text_activity_empty
            )

        // =====================================
        // CONFIGURE RECYCLERVIEW
        // =====================================

        val activityAdapter = ActivityAdapter()

        recyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        recyclerView.adapter = activityAdapter

        // =====================================
        // OBSERVE VISIT HISTORY
        // =====================================

        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                visitViewModel.visitHistory.collect { visits ->

                    // Display completed visits
                    activityAdapter.submitList(visits)

                    // Update visit count
                    textActivityCount.text =
                        "${visits.size} visits found"

                    // Display empty message when needed
                    textActivityEmpty.visibility =
                        if (visits.isEmpty()) {

                            View.VISIBLE

                        } else {

                            View.GONE
                        }

                    // Display RecyclerView when visits exist
                    recyclerView.visibility =
                        if (visits.isNotEmpty()) {

                            View.VISIBLE

                        } else {

                            View.GONE
                        }
                }
            }
        }
    }

    // =====================================
    // CLEAN UP RESOURCES
    // =====================================

    override fun onDestroyView() {

        view?.findViewById<RecyclerView>(
            R.id.recycler_activity
        )?.adapter = null

        super.onDestroyView()
    }
}