package com.example.smartgeo_taggedlandmarks.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.smartgeo_taggedlandmarks.R
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.repository.LandmarkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.CopyrightOverlay
import java.io.File
import java.util.Locale

class MapFragment : Fragment(R.layout.fragment_map) {

    private var mapView: MapView? = null

    private lateinit var repository: LandmarkRepository

    private val bangladeshCenter = GeoPoint(23.6850, 90.3563)

    private var isRefreshing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val context = requireContext().applicationContext

        // Configure osmdroid
        Configuration.getInstance().apply {

            load(
                context,
                context.getSharedPreferences(
                    "osmdroid_preferences",
                    Context.MODE_PRIVATE
                )
            )

            // Identify this application
            userAgentValue =
                "SmartGeoTaggedLandmarks/1.0 (${context.packageName})"

            // Configure local map tile storage
            osmdroidBasePath =
                File(context.filesDir, "osmdroid")

            osmdroidTileCache =
                File(osmdroidBasePath, "tiles")

            osmdroidTileCache.mkdirs()
        }

        repository = LandmarkRepository(context)
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        val map = view.findViewById<MapView>(
            R.id.landmark_map
        )

        mapView = map

        val btnReset = view.findViewById<Button>(
            R.id.btn_reset_map
        )

        val btnRefresh = view.findViewById<Button>(
            R.id.btn_refresh_map
        )

        val textStatus = view.findViewById<TextView>(
            R.id.text_map_status
        )

        val progressMap = view.findViewById<ProgressBar>(
            R.id.progress_map
        )

        // Configure map
        initializeMap(map)

        // Reset map position
        btnReset.setOnClickListener {
            resetMap()
        }

        // Refresh landmark data
        btnRefresh.setOnClickListener {

            refreshLandmarks(
                progressMap,
                textStatus,
                btnRefresh
            )
        }

        // Observe landmark data from Room
        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                repository.landmarks.collect { landmarks ->

                    displayMarkers(landmarks)
                }
            }
        }

        // Fetch latest landmarks
        refreshLandmarks(
            progressMap,
            textStatus,
            btnRefresh
        )
    }

    // Initialize map and tile provider
    private fun initializeMap(map: MapView) {

        val tileSource = XYTileSource(
            "CyclOSMBasemap",
            1,
            20,
            256,
            ".png",
            arrayOf(
                "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/"
            ),
            "© OpenStreetMap contributors | CyclOSM"
        )

        map.setTileSource(tileSource)

        // Enable zooming and map gestures
        map.setMultiTouchControls(true)

        // Restrict zoom to supported levels
        map.minZoomLevel = 1.0
        map.maxZoomLevel = 20.0

        // Display tile provider attribution
        val attribution = CopyrightOverlay(
            requireContext()
        )

        map.overlays.add(attribution)

        // Initial map position
        resetMap()
    }

    // Center map on Bangladesh
    private fun resetMap() {

        mapView?.controller?.apply {

            setZoom(7.0)

            setCenter(bangladeshCenter)
        }
    }

    // Fetch updated landmarks from faculty API
    private fun refreshLandmarks(
        progressBar: ProgressBar,
        textStatus: TextView,
        refreshButton: Button
    ) {

        if (isRefreshing) return

        isRefreshing = true

        progressBar.visibility = View.VISIBLE
        textStatus.visibility = View.GONE
        refreshButton.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {

            try {

                repository.refreshLandmarks()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                textStatus.text =
                    "Unable to refresh. Showing cached landmarks if available."

                textStatus.visibility = View.VISIBLE

            } finally {

                isRefreshing = false

                progressBar.visibility = View.GONE
                refreshButton.isEnabled = true
            }
        }
    }

    // Display active landmark markers
    private fun displayMarkers(
        landmarks: List<LandmarkEntity>
    ) {

        val map = mapView ?: return

        // Remove previously displayed markers
        val oldMarkers =
            map.overlays.filterIsInstance<Marker>()

        oldMarkers.forEach { marker ->

            marker.closeInfoWindow()

            map.overlays.remove(marker)
        }

        // Exclude deleted landmarks and invalid data
        val activeLandmarks = landmarks.filter {

            it.is_active == 1 &&
                    it.lat in -90.0..90.0 &&
                    it.lon in -180.0..180.0 &&
                    it.score.isFinite()
        }

        if (activeLandmarks.isEmpty()) {

            map.invalidate()
            return
        }

        // Calculate minimum and maximum scores
        val minScore =
            activeLandmarks.minOf { it.score }

        val maxScore =
            activeLandmarks.maxOf { it.score }

        // Create marker icons for the three score categories
        val lowIcon = createMarkerIcon(
            Color.parseColor("#D32F2F")
        )

        val mediumIcon = createMarkerIcon(
            Color.parseColor("#F9A825")
        )

        val highIcon = createMarkerIcon(
            Color.parseColor("#388E3C")
        )

        // Create markers using dynamic landmark data
        activeLandmarks.forEach { landmark ->

            val marker = Marker(map)

            marker.position = GeoPoint(
                landmark.lat,
                landmark.lon
            )

            marker.setAnchor(
                Marker.ANCHOR_CENTER,
                Marker.ANCHOR_BOTTOM
            )

            marker.title = landmark.title

            marker.snippet = String.format(
                Locale.getDefault(),
                "Score: %.2f\nVisits: %d\nAverage distance: %.2f m",
                landmark.score,
                landmark.visit_count,
                landmark.avg_distance
            )

            // Calculate relative score
            val normalizedScore = normalizeScore(
                landmark.score,
                minScore,
                maxScore
            )

            // Select marker icon
            marker.icon = when {

                normalizedScore < 0.33 ->
                    lowIcon

                normalizedScore < 0.67 ->
                    mediumIcon

                else ->
                    highIcon
            }

            // Display landmark details on marker click
            marker.setOnMarkerClickListener {
                    clickedMarker, _ ->

                map.overlays
                    .filterIsInstance<Marker>()
                    .forEach {
                        it.closeInfoWindow()
                    }

                clickedMarker.showInfoWindow()

                true
            }

            map.overlays.add(marker)
        }

        // Redraw map
        map.invalidate()
    }

    // Convert score to a relative value between 0 and 1
    private fun normalizeScore(
        score: Double,
        minScore: Double,
        maxScore: Double
    ): Double {

        // Equal scores belong to the medium category
        if (maxScore == minScore) {

            return 0.5
        }

        return (
                (score - minScore) /
                        (maxScore - minScore)
                ).coerceIn(0.0, 1.0)
    }

    // Draw a custom colored marker
    private fun createMarkerIcon(
        color: Int
    ): BitmapDrawable {

        val density =
            resources.displayMetrics.density

        val width = (32 * density).toInt()

        val height = (40 * density).toInt()

        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        bitmap.density =
            resources.displayMetrics.densityDpi

        val canvas = Canvas(bitmap)

        canvas.scale(density, density)

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG
        )

        val markerShape = Path().apply {

            moveTo(16f, 38f)

            cubicTo(
                12f, 32f,
                2f, 22f,
                2f, 16f
            )

            cubicTo(
                2f, -3f,
                30f, -3f,
                30f, 16f
            )

            cubicTo(
                30f, 22f,
                20f, 32f,
                16f, 38f
            )

            close()
        }

        // Fill marker with score-based color
        paint.color = color
        paint.style = Paint.Style.FILL

        canvas.drawPath(
            markerShape,
            paint
        )

        // Draw white border
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f

        canvas.drawPath(
            markerShape,
            paint
        )

        // Draw white center circle
        paint.style = Paint.Style.FILL

        canvas.drawCircle(
            16f,
            15f,
            5f,
            paint
        )

        return BitmapDrawable(
            resources,
            bitmap
        )
    }

    // Resume map operations
    override fun onResume() {

        super.onResume()

        mapView?.onResume()
    }

    // Pause map operations
    override fun onPause() {

        mapView?.onPause()

        super.onPause()
    }

    // Release map resources
    override fun onDestroyView() {

        mapView?.onDetach()

        mapView = null

        super.onDestroyView()
    }
}