package com.example.smartgeo_taggedlandmarks.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.smartgeo_taggedlandmarks.R
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.database.DeletedLandmarkEntity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import java.io.ByteArrayOutputStream
import java.util.Locale

class AddViewFragment : Fragment(R.layout.fragment_add_view) {

    private val viewModel: AddViewViewModel by viewModels()

    private var manageAdapter: ManageLandmarkAdapter? = null

    private var selectedImage: MultipartBody.Part? = null

    private var isPreparingImage = false

    private var isGettingLocation = false

    private var locationToken: CancellationTokenSource? = null

    companion object {

        private const val MAX_IMAGE_SIZE = 2 * 1024 * 1024
    }

    // =====================================
    // LOCATION PERMISSION LAUNCHER
    // =====================================

    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            if (view != null) {

                if (hasLocationPermission()) {

                    fetchCurrentLocation()

                } else {

                    showMessage(
                        "Location permission denied. " +
                                "You can enter coordinates manually."
                    )
                }
            }
        }

    // =====================================
    // IMAGE PICKER LAUNCHER
    // =====================================

    private val imagePicker =
        registerForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->

            if (uri != null && view != null) {

                prepareImage(uri)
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

        configureSections(view)

        configureManageList(view)

        configureButtons(view)

        observeViewModel()

        updateControls()
    }

    // Automatically fetch GPS on first opening
    override fun onViewStateRestored(
        savedInstanceState: Bundle?
    ) {

        super.onViewStateRestored(savedInstanceState)

        val root = view ?: return

        val latitude =
            root.findViewById<EditText>(
                R.id.input_latitude
            )

        val longitude =
            root.findViewById<EditText>(
                R.id.input_longitude
            )

        if (
            savedInstanceState == null &&
            latitude.text.isBlank() &&
            longitude.text.isBlank()
        ) {

            requestCurrentLocation()
        }
    }

    // =====================================
    // SECTION NAVIGATION
    // =====================================

    private fun configureSections(root: View) {

        val btnShowAdd =
            root.findViewById<Button>(
                R.id.btn_show_add
            )

        val btnShowManage =
            root.findViewById<Button>(
                R.id.btn_show_manage
            )

        btnShowAdd.setOnClickListener {

            showSection(false)
        }

        btnShowManage.setOnClickListener {

            showSection(true)

            renderManageList()
        }

        showSection(false)
    }

    private fun showSection(showManage: Boolean) {

        val root = view ?: return

        root.findViewById<View>(
            R.id.section_add_landmark
        ).isVisible = !showManage

        root.findViewById<View>(
            R.id.section_manage_landmarks
        ).isVisible = showManage
    }

    // =====================================
    // CONFIGURE MANAGE LANDMARKS LIST
    // =====================================

    private fun configureManageList(root: View) {

        val recyclerView =
            root.findViewById<RecyclerView>(
                R.id.recycler_manage_landmarks
            )

        val spinner =
            root.findViewById<Spinner>(
                R.id.spinner_landmark_status
            )

        manageAdapter = ManageLandmarkAdapter(

            onDeleteClick = { landmark ->

                confirmDelete(landmark)
            },

            onRestoreClick = { landmark ->

                confirmRestore(landmark)
            }
        )

        recyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        recyclerView.adapter = manageAdapter

        val options = listOf(
            "Active Landmarks",
            "Deleted Landmarks"
        )

        val spinnerAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            options
        )

        spinnerAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinner.adapter = spinnerAdapter

        spinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {

                    renderManageList()
                }

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) {
                    // No action required
                }
            }
    }

    // =====================================
    // DISPLAY ACTIVE OR DELETED LANDMARKS
    // =====================================

    private fun renderManageList() {

        val root = view ?: return

        val spinner =
            root.findViewById<Spinner>(
                R.id.spinner_landmark_status
            )

        val textCount =
            root.findViewById<TextView>(
                R.id.text_manage_count
            )

        val textEmpty =
            root.findViewById<TextView>(
                R.id.text_manage_empty
            )

        if (spinner.selectedItemPosition == 1) {

            val deleted = viewModel.deletedLandmarks.value

            manageAdapter?.submitDeletedLandmarks(deleted)

            textCount.text =
                "${deleted.size} deleted landmarks"

            textEmpty.text =
                "No deleted landmarks found"

            textEmpty.isVisible = deleted.isEmpty()

        } else {

            val active = viewModel.landmarks.value

            manageAdapter?.submitActiveLandmarks(active)

            textCount.text =
                "${active.size} active landmarks"

            textEmpty.text =
                "No active landmarks found"

            textEmpty.isVisible = active.isEmpty()
        }
    }

    // =====================================
    // CONFIGURE BUTTONS
    // =====================================

    private fun configureButtons(root: View) {

        // Get GPS location
        root.findViewById<Button>(
            R.id.btn_get_location
        ).setOnClickListener {

            requestCurrentLocation()
        }

        // Select image
        root.findViewById<Button>(
            R.id.btn_select_image
        ).setOnClickListener {

            if (!isBusy()) {

                imagePicker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts
                            .PickVisualMedia.ImageOnly
                    )
                )
            }
        }

        // Remove selected image
        root.findViewById<Button>(
            R.id.btn_remove_image
        ).setOnClickListener {

            removeSelectedImage()
        }

        // Create landmark
        root.findViewById<Button>(
            R.id.btn_create_landmark
        ).setOnClickListener {

            submitLandmark()
        }

        // Clear form
        root.findViewById<Button>(
            R.id.btn_clear_form
        ).setOnClickListener {

            clearForm()
        }

        // Refresh manage list
        root.findViewById<Button>(
            R.id.btn_refresh_manage
        ).setOnClickListener {

            if (!isBusy()) {

                viewModel.refreshLandmarks()
            }
        }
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
    // REQUEST CURRENT LOCATION
    // =====================================

    private fun requestCurrentLocation() {

        if (isBusy()) return

        if (hasLocationPermission()) {

            fetchCurrentLocation()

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
    // FETCH GPS COORDINATES
    // =====================================

    @SuppressLint("MissingPermission")
    private fun fetchCurrentLocation() {

        if (!hasLocationPermission()) return

        if (isGettingLocation) return

        isGettingLocation = true

        updateControls()

        val fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(
                requireContext()
            )

        locationToken?.cancel()

        val token = CancellationTokenSource()

        locationToken = token

        try {

            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                token.token
            ).addOnCompleteListener { task ->

                // Ignore results from cancelled requests
                if (locationToken == token) {

                    locationToken = null

                    isGettingLocation = false

                    val root = view

                    if (root != null) {

                        val location =
                            if (task.isSuccessful) {
                                task.result
                            } else {
                                null
                            }

                        if (location != null) {

                            val latitude =
                                root.findViewById<EditText>(
                                    R.id.input_latitude
                                )

                            val longitude =
                                root.findViewById<EditText>(
                                    R.id.input_longitude
                                )

                            latitude.setText(
                                location.latitude.toString()
                            )

                            longitude.setText(
                                location.longitude.toString()
                            )

                            showMessage(
                                "Current location retrieved successfully.",
                                true
                            )

                        } else {

                            showMessage(
                                "Unable to retrieve location. " +
                                        "Enable location services or enter coordinates manually."
                            )
                        }

                        updateControls()
                    }
                }
            }

        } catch (e: Exception) {

            locationToken = null

            isGettingLocation = false

            showMessage(
                "Unable to retrieve current location."
            )

            updateControls()
        }
    }

    // =====================================
    // PREPARED IMAGE DATA
    // =====================================

    private data class PreparedImage(

        val part: MultipartBody.Part,

        val bytes: ByteArray,

        val fileName: String
    )

    // =====================================
    // VALIDATE AND PREPARE SELECTED IMAGE
    // =====================================

    private fun prepareImage(uri: Uri) {

        if (isPreparingImage) return

        isPreparingImage = true

        updateControls()

        val resolver = requireContext().contentResolver

        viewLifecycleOwner.lifecycleScope.launch {

            try {

                val preparedImage =
                    withContext(Dispatchers.IO) {

                        val mimeType =
                            resolver.getType(uri)

                        val extension = when (mimeType) {

                            "image/jpeg" -> "jpg"

                            "image/png" -> "png"

                            "image/webp" -> "webp"

                            else -> throw IllegalArgumentException(
                                "Only JPEG, PNG and WebP images are supported."
                            )
                        }

                        val output = ByteArrayOutputStream()

                        val inputStream =
                            resolver.openInputStream(uri)
                                ?: throw IllegalArgumentException(
                                    "Unable to open selected image."
                                )

                        inputStream.use { input ->

                            val buffer = ByteArray(8192)

                            var totalBytes = 0

                            while (true) {

                                val bytesRead =
                                    input.read(buffer)

                                if (bytesRead == -1) break

                                totalBytes += bytesRead

                                // Reject images larger than 2 MB
                                require(
                                    totalBytes <= MAX_IMAGE_SIZE
                                ) {

                                    "The selected image exceeds 2 MB. " +
                                            "Please select a smaller image."
                                }

                                output.write(
                                    buffer,
                                    0,
                                    bytesRead
                                )
                            }
                        }

                        val bytes = output.toByteArray()

                        require(bytes.isNotEmpty()) {

                            "Selected image is empty."
                        }

                        val fileName =
                            "landmark.$extension"

                        // Compatible with existing OkHttp version
                        val requestBody = RequestBody.create(
                            MediaType.parse(
                                requireNotNull(mimeType)
                            ),
                            bytes
                        )

                        val imagePart =
                            MultipartBody.Part.createFormData(
                                "image",
                                fileName,
                                requestBody
                            )

                        PreparedImage(
                            part = imagePart,
                            bytes = bytes,
                            fileName = fileName
                        )
                    }

                selectedImage = preparedImage.part

                val root = view ?: return@launch

                val preview =
                    root.findViewById<ImageView>(
                        R.id.image_landmark_preview
                    )

                val imageSize =
                    preparedImage.bytes.size / 1024.0

                Glide.with(root)
                    .load(preparedImage.bytes)
                    .fitCenter()
                    .into(preview)

                root.findViewById<TextView>(
                    R.id.text_selected_image
                ).text = String.format(
                    Locale.getDefault(),
                    "%s (%.1f KB)",
                    preparedImage.fileName,
                    imageSize
                )

                showMessage(
                    "Image selected successfully.",
                    true
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                // Display image validation error
                val errorMessage =
                    e.message ?: "Unable to select image."

                showMessage(errorMessage)

                // Show an error dialog to the user
                if (view != null) {

                    context?.let { ctx ->

                        AlertDialog.Builder(ctx)
                            .setTitle("Image Selection Failed")
                            .setMessage(errorMessage)
                            .setPositiveButton("OK", null)
                            .show()
                    }
                }

            } finally {

                isPreparingImage = false

                updateControls()
            }
        }
    }

    // =====================================
    // REMOVE SELECTED IMAGE
    // =====================================

    private fun removeSelectedImage() {

        selectedImage = null

        val root = view ?: return

        val preview =
            root.findViewById<ImageView>(
                R.id.image_landmark_preview
            )

        Glide.with(root).clear(preview)

        preview.setImageResource(
            android.R.drawable.ic_menu_gallery
        )

        root.findViewById<TextView>(
            R.id.text_selected_image
        ).text = "No image selected"

        updateControls()
    }

    // =====================================
    // VALIDATE AND CREATE LANDMARK
    // =====================================

    private fun submitLandmark() {

        if (isBusy()) return

        val root = view ?: return

        val titleInput =
            root.findViewById<EditText>(
                R.id.input_landmark_title
            )

        val latitudeInput =
            root.findViewById<EditText>(
                R.id.input_latitude
            )

        val longitudeInput =
            root.findViewById<EditText>(
                R.id.input_longitude
            )

        val title =
            titleInput.text.toString().trim()

        val latitude =
            latitudeInput.text.toString()
                .trim().toDoubleOrNull()

        val longitude =
            longitudeInput.text.toString()
                .trim().toDoubleOrNull()

        titleInput.error = null
        latitudeInput.error = null
        longitudeInput.error = null

        // Validate title
        if (title.isBlank()) {

            titleInput.error =
                "Enter landmark title"

            titleInput.requestFocus()

            return
        }

        // Validate latitude
        if (
            latitude == null ||
            latitude !in -90.0..90.0
        ) {

            latitudeInput.error =
                "Latitude must be between -90 and 90"

            latitudeInput.requestFocus()

            return
        }

        // Validate longitude
        if (
            longitude == null ||
            longitude !in -180.0..180.0
        ) {

            longitudeInput.error =
                "Longitude must be between -180 and 180"

            longitudeInput.requestFocus()

            return
        }

        // Submit landmark to faculty API
        viewModel.createLandmark(
            title = title,
            latitude = latitude,
            longitude = longitude,
            image = selectedImage
        )
    }

    // =====================================
    // DELETE CONFIRMATION
    // =====================================

    private fun confirmDelete(
        landmark: LandmarkEntity
    ) {

        if (isBusy()) return

        AlertDialog.Builder(requireContext())

            .setTitle("Delete Landmark")

            .setMessage(
                "Are you sure you want to delete " +
                        "\"${landmark.title}\"?\n\n" +
                        "You can restore it later."
            )

            .setNegativeButton("Cancel", null)

            .setPositiveButton("Delete") { _, _ ->

                if (!isBusy()) {

                    viewModel.deleteLandmark(landmark)
                }
            }

            .show()
    }

    // =====================================
    // RESTORE CONFIRMATION
    // =====================================

    private fun confirmRestore(
        landmark: DeletedLandmarkEntity
    ) {

        if (isBusy()) return

        AlertDialog.Builder(requireContext())

            .setTitle("Restore Landmark")

            .setMessage(
                "Do you want to restore " +
                        "\"${landmark.title}\"?"
            )

            .setNegativeButton("Cancel", null)

            .setPositiveButton("Restore") { _, _ ->

                if (!isBusy()) {

                    viewModel.restoreLandmark(landmark)
                }
            }

            .show()
    }

    // =====================================
    // CLEAR ADD LANDMARK FORM
    // =====================================

    private fun clearForm() {

        val root = view ?: return

        val inputIds = listOf(
            R.id.input_landmark_title,
            R.id.input_latitude,
            R.id.input_longitude
        )

        inputIds.forEach { id ->

            val input =
                root.findViewById<EditText>(id)

            input.text.clear()

            input.error = null

            input.clearFocus()
        }

        removeSelectedImage()
    }

    // =====================================
    // OBSERVE VIEWMODEL
    // =====================================

    private fun observeViewModel() {

        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                // Observe active and deleted landmarks
                launch {

                    combine(
                        viewModel.landmarks,
                        viewModel.deletedLandmarks
                    ) { _, _ ->

                        Unit

                    }.collect {

                        renderManageList()
                    }
                }

                // Observe loading state
                launch {

                    viewModel.isLoading.collect {

                        updateControls()
                    }
                }

                // Observe operation results
                launch {

                    viewModel.message.collect { message ->

                        if (message != null) {

                            showMessage(
                                message.text,
                                message.isSuccess
                            )

                            // Clear form only after creation
                            if (
                                message.isSuccess &&
                                message.operation ==
                                AddViewViewModel.Operation.CREATE
                            ) {

                                clearForm()
                            }

                            viewModel.clearMessage()
                        }
                    }
                }
            }
        }
    }

    // =====================================
    // CHECK SCREEN BUSY STATE
    // =====================================

    private fun isBusy(): Boolean {

        return viewModel.isLoading.value ||
                isPreparingImage ||
                isGettingLocation
    }

    // =====================================
    // UPDATE UI CONTROL STATES
    // =====================================

    private fun updateControls() {

        val root = view ?: return

        val busy = isBusy()

        root.findViewById<ProgressBar>(
            R.id.progress_add_view
        ).isVisible = busy

        val controlIds = listOf(
            R.id.btn_create_landmark,
            R.id.btn_get_location,
            R.id.btn_select_image,
            R.id.btn_remove_image,
            R.id.btn_clear_form,
            R.id.btn_refresh_manage,
            R.id.input_landmark_title,
            R.id.input_latitude,
            R.id.input_longitude
        )

        controlIds.forEach { id ->

            root.findViewById<View>(
                id
            ).isEnabled = !busy
        }

        root.findViewById<Button>(
            R.id.btn_remove_image
        ).isVisible = selectedImage != null

        manageAdapter?.setActionsEnabled(!busy)
    }

    // =====================================
    // DISPLAY SUCCESS OR ERROR MESSAGE
    // =====================================

    private fun showMessage(
        message: String,
        isSuccess: Boolean = false
    ) {

        val root = view ?: return

        val textStatus =
            root.findViewById<TextView>(
                R.id.text_add_view_status
            )

        textStatus.text = message

        textStatus.isVisible = true

        // Show Toast for successful operations
        if (isSuccess) {

            Toast.makeText(
                requireContext(),
                message,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // =====================================
    // CLEAN UP FRAGMENT RESOURCES
    // =====================================

    override fun onDestroyView() {

        val token = locationToken

        locationToken = null

        token?.cancel()

        view?.findViewById<RecyclerView>(
            R.id.recycler_manage_landmarks
        )?.adapter = null

        manageAdapter = null

        selectedImage = null

        isPreparingImage = false

        isGettingLocation = false

        super.onDestroyView()
    }
}