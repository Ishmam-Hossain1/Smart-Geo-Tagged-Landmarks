package com.example.smartgeo_taggedlandmarks.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.smartgeo_taggedlandmarks.R
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LandmarksFragment : Fragment(R.layout.fragment_landmarks) {

    private val viewModel: LandmarkViewModel by viewModels()

    private val visitViewModel: VisitViewModel by viewModels()

    private var selectedLandmark: LandmarkEntity? = null

    private var isGettingLocation = false

    private var locationToken: CancellationTokenSource? = null

    // =====================================
    // LOCATION PERMISSION LAUNCHER
    // =====================================

    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            if (view != null) {

                if (hasLocationPermission()) {

                    fetchVisitLocation()

                } else {

                    selectedLandmark = null

                    showVisitError(
                        "Location permission is required to visit a landmark."
                    )
                }
            }
        }

    // =====================================
    // INITIALIZE SCREEN
    // =====================================

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {

        super.onViewCreated(view, savedInstanceState)

        // Initialize UI components
        val recyclerView =
            view.findViewById<RecyclerView>(
                R.id.recycler_landmarks
            )

        val spinnerSort =
            view.findViewById<Spinner>(
                R.id.spinner_sort
            )

        val inputMinScore =
            view.findViewById<EditText>(
                R.id.input_min_score
            )

        val btnFilter =
            view.findViewById<Button>(
                R.id.btn_filter
            )

        val btnReset =
            view.findViewById<Button>(
                R.id.btn_reset_filter
            )

        val btnRefresh =
            view.findViewById<Button>(
                R.id.btn_refresh
            )

        val progressLoading =
            view.findViewById<ProgressBar>(
                R.id.progress_loading
            )

        val textStatus =
            view.findViewById<TextView>(
                R.id.text_status
            )

        val textLandmarkCount =
            view.findViewById<TextView>(
                R.id.text_landmark_count
            )

        val textEmpty =
            view.findViewById<TextView>(
                R.id.text_empty
            )

        // =====================================
        // CONFIGURE RECYCLERVIEW
        // =====================================

        val landmarkAdapter = LandmarkAdapter(

            onVisitClick = { landmark ->

                requestVisit(landmark)
            }
        )

        val layoutManager =
            LinearLayoutManager(requireContext())

        recyclerView.layoutManager = layoutManager

        recyclerView.adapter = landmarkAdapter

        // =====================================
        // CONFIGURE SORTING
        // =====================================

        val sortOptions = listOf(
            "High to Low",
            "Low to High"
        )

        val sortAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            sortOptions
        )

        sortAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinnerSort.adapter = sortAdapter

        spinnerSort.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {

                    viewModel.setSortOrder(position == 0)
                }

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) {

                    // No action required
                }
            }

        // =====================================
        // APPLY MINIMUM SCORE FILTER
        // =====================================

        btnFilter.setOnClickListener {

            val input =
                inputMinScore.text.toString().trim()

            if (input.isEmpty()) {

                inputMinScore.error = null

                viewModel.setMinimumScore(null)

            } else {

                val minimumScore =
                    input.toDoubleOrNull()

                if (
                    minimumScore == null ||
                    !minimumScore.isFinite()
                ) {

                    inputMinScore.error =
                        "Enter a valid score"

                } else {

                    inputMinScore.error = null

                    viewModel.setMinimumScore(
                        minimumScore
                    )
                }
            }
        }

        // =====================================
        // RESET FILTER AND SORTING
        // =====================================

        btnReset.setOnClickListener {

            inputMinScore.text.clear()

            inputMinScore.error = null

            spinnerSort.setSelection(0)

            viewModel.setMinimumScore(null)

            viewModel.setSortOrder(true)
        }

        // =====================================
        // REFRESH LANDMARK DATA
        // =====================================

        btnRefresh.setOnClickListener {

            viewModel.refreshLandmarks()
        }

        // =====================================
        // OBSERVE LANDMARK VIEWMODEL
        // =====================================

        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                // Observe landmarks and loading state
                launch {

                    combine(
                        viewModel.landmarks,
                        viewModel.isLoading
                    ) { landmarks, isLoading ->

                        Pair(landmarks, isLoading)

                    }.collect { (landmarks, isLoading) ->

                        val listChanged =
                            landmarkAdapter.currentList != landmarks

                        landmarkAdapter.submitList(landmarks) {

                            if (
                                listChanged &&
                                landmarks.isNotEmpty()
                            ) {

                                layoutManager
                                    .scrollToPositionWithOffset(0, 0)
                            }
                        }

                        textLandmarkCount.text =
                            "${landmarks.size} landmarks found"

                        textEmpty.visibility =
                            if (
                                landmarks.isEmpty() &&
                                !isLoading
                            ) {

                                View.VISIBLE

                            } else {

                                View.GONE
                            }

                        progressLoading.visibility =
                            if (isLoading) {

                                View.VISIBLE

                            } else {

                                View.GONE
                            }

                        btnRefresh.isEnabled =
                            !isLoading
                    }
                }

                // Observe API and network errors
                launch {

                    viewModel.errorMessage.collect { message ->

                        if (message.isNullOrEmpty()) {

                            textStatus.visibility =
                                View.GONE

                        } else {

                            textStatus.text = message

                            textStatus.visibility =
                                View.VISIBLE
                        }
                    }
                }
            }
        }

        // Observe visit submission and completion results
        observeVisitMessages()

        // Fetch latest landmarks when screen opens
        viewModel.refreshLandmarks()
    }

    // =====================================
    // CHECK LOCATION PERMISSION
    // =====================================

    private fun hasLocationPermission(): Boolean {

        val context = requireContext()

        val finePermission =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarsePermission =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        return finePermission || coarsePermission
    }

    // =====================================
    // REQUEST LANDMARK VISIT
    // =====================================

    private fun requestVisit(
        landmark: LandmarkEntity
    ) {

        // Prevent simultaneous visit submissions
        if (
            isGettingLocation ||
            selectedLandmark != null ||
            visitViewModel.isLoading.value
        ) {

            Toast.makeText(
                requireContext(),
                "Please wait for the current visit request.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        // Check landmark status
        if (landmark.is_active != 1) {

            showVisitError(
                "This landmark is no longer active."
            )

            return
        }

        selectedLandmark = landmark

        // Request GPS permission if needed
        if (hasLocationPermission()) {

            fetchVisitLocation()

        } else {

            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // =====================================
    // RETRIEVE CURRENT GPS LOCATION
    // =====================================

    @SuppressLint("MissingPermission")
    private fun fetchVisitLocation() {

        val landmark = selectedLandmark ?: return

        if (!hasLocationPermission()) {

            selectedLandmark = null

            showVisitError(
                "Location permission is required."
            )

            return
        }

        if (isGettingLocation) return

        isGettingLocation = true

        val fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(
                requireContext()
            )

        locationToken?.cancel()

        val token = CancellationTokenSource()

        locationToken = token

        Toast.makeText(
            requireContext(),
            "Retrieving current location...",
            Toast.LENGTH_SHORT
        ).show()

        try {

            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                token.token
            ).addOnCompleteListener { task ->

                // Ignore cancelled or outdated requests
                if (locationToken == token) {

                    locationToken = null

                    isGettingLocation = false

                    selectedLandmark = null

                    if (view != null) {

                        val location =
                            if (task.isSuccessful) {

                                task.result

                            } else {

                                null
                            }

                        if (location != null) {

                            // Save visit locally and schedule worker
                            visitViewModel.queueVisit(

                                landmark = landmark,

                                userLatitude =
                                    location.latitude,

                                userLongitude =
                                    location.longitude
                            )

                        } else {

                            showVisitError(
                                "Unable to retrieve GPS location. " +
                                        "Enable location services and try again."
                            )
                        }
                    }
                }
            }

        } catch (e: Exception) {

            locationToken = null

            isGettingLocation = false

            selectedLandmark = null

            token.cancel()

            showVisitError(
                "Unable to retrieve current location."
            )
        }
    }

    // =====================================
    // OBSERVE VISIT SUBMISSION AND RESULTS
    // =====================================

    private fun observeVisitMessages() {

        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.RESUMED
            ) {

                // Observe initial visit submission messages
                launch {

                    visitViewModel.message.collect { message ->

                        if (message != null) {

                            if (message.isSuccess) {

                                Toast.makeText(
                                    requireContext(),
                                    message.text,
                                    Toast.LENGTH_LONG
                                ).show()

                            } else {

                                showVisitError(message.text)
                            }

                            visitViewModel.clearMessage()
                        }
                    }
                }

                // Observe completed and failed background visits
                launch {

                    visitViewModel.resultMessages.collect { message ->

                        if (message.isSuccess) {

                            // Display landmark name and calculated distance
                            Toast.makeText(
                                requireContext(),
                                message.text,
                                Toast.LENGTH_LONG
                            ).show()

                        } else {

                            // Display failed visit error
                            showVisitError(message.text)
                        }
                    }
                }
            }
        }
    }

    // =====================================
    // DISPLAY VISIT ERROR
    // =====================================

    private fun showVisitError(message: String) {

        if (view == null) return

        context?.let { ctx ->

            if (
                viewLifecycleOwner.lifecycle.currentState
                    .isAtLeast(Lifecycle.State.RESUMED)
            ) {

                AlertDialog.Builder(ctx)
                    .setTitle("Visit Failed")
                    .setMessage(message)
                    .setPositiveButton("OK", null)
                    .show()

            } else {

                Toast.makeText(
                    ctx,
                    message,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // =====================================
    // CLEAN UP RESOURCES
    // =====================================

    override fun onDestroyView() {

        val token = locationToken

        locationToken = null

        token?.cancel()

        selectedLandmark = null

        isGettingLocation = false

        view?.findViewById<RecyclerView>(
            R.id.recycler_landmarks
        )?.adapter = null

        super.onDestroyView()
    }
}