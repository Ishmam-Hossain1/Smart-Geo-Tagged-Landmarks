package com.example.smartgeo_taggedlandmarks.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.smartgeo_taggedlandmarks.BuildConfig
import com.example.smartgeo_taggedlandmarks.api.RetrofitClient
import com.example.smartgeo_taggedlandmarks.database.AppDatabase
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.database.DeletedLandmarkEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MultipartBody

class LandmarkRepository(context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val dao = database.appDao()
    private val api = RetrofitClient.apiService

    companion object {

        // Prevent simultaneous landmark modifications
        private val operationMutex = Mutex()
    }

    // Observe locally cached active landmarks
    val landmarks = dao.getLandmarks()

    // Observe locally tracked deleted landmarks
    val deletedLandmarks = dao.getDeletedLandmarks()

    // =====================================
    // FETCH LANDMARKS
    // =====================================

    suspend fun refreshLandmarks() {

        operationMutex.withLock {

            fetchAndCacheLandmarks()
        }
    }

    private suspend fun fetchAndCacheLandmarks() {

        val response = api.getLandmarks(
            BuildConfig.API_KEY
        )

        val entities = response
            .filter { it.is_active == 1 }
            .map {

                LandmarkEntity(
                    id = it.id,

                    // Handle null or empty landmark titles
                    title = it.title
                        ?.takeIf { title ->
                            title.isNotBlank()
                        }
                        ?: "Untitled Landmark",

                    lat = it.lat,
                    lon = it.lon,
                    image = it.image,
                    is_active = it.is_active,
                    visit_count = it.visit_count,
                    avg_distance = it.avg_distance,
                    score = it.score
                )
            }

        database.withTransaction {

            // Replace cached active landmarks
            dao.replaceLandmarks(entities)

            // Remove deleted records if they have
            // already been restored on the server
            val activeIds =
                entities.map { it.id }.toSet()

            dao.getDeletedLandmarks().first()

                .filter {
                    it.landmarkId in activeIds
                }

                .forEach {

                    dao.deleteDeletedLandmark(it)
                }
        }
    }

    // =====================================
    // CREATE LANDMARK
    // =====================================

    suspend fun createLandmark(
        title: String,
        latitude: Double,
        longitude: Double,
        image: MultipartBody.Part?
    ): Boolean = operationMutex.withLock {

        // Validate landmark title
        require(title.isNotBlank()) {

            "Landmark title is required."
        }

        // Validate latitude
        require(latitude in -90.0..90.0) {

            "Invalid latitude."
        }

        // Validate longitude
        require(longitude in -180.0..180.0) {

            "Invalid longitude."
        }

        // Construct multipart form-data directly
        val bodyBuilder = MultipartBody.Builder()

            .setType(MultipartBody.FORM)

            .addFormDataPart(
                "title",
                title.trim()
            )

            .addFormDataPart(
                "lat",
                latitude.toString()
            )

            .addFormDataPart(
                "lon",
                longitude.toString()
            )

        // Attach optional image
        if (image != null) {

            bodyBuilder.addPart(image)
        }

        // Build multipart request body
        val requestBody = bodyBuilder.build()

        // Send creation request to faculty API
        val response = api.createLandmark(

            key = BuildConfig.API_KEY,

            body = requestBody
        )

        // Verify returned landmark ID
        check(response.id.isNotBlank()) {

            "Server did not return a landmark ID."
        }

        // Refresh cached landmarks
        refreshAfterMutation()
    }

    // =====================================
    // SOFT DELETE LANDMARK
    // =====================================

    suspend fun deleteLandmark(
        landmark: LandmarkEntity
    ): Boolean = operationMutex.withLock {

        // Request soft deletion from server
        val response = api.deleteLandmark(

            key = BuildConfig.API_KEY,

            id = landmark.id
        )

        // Verify server response
        check(response.status == "deleted") {

            "Landmark deletion failed."
        }

        // Update local database
        database.withTransaction {

            val deletedLandmark =
                DeletedLandmarkEntity(

                    landmarkId = landmark.id,

                    title = landmark.title,

                    deletedAt = System.currentTimeMillis()
                )

            // Remember landmark for restoration
            dao.insertDeletedLandmark(
                deletedLandmark
            )

            // Remove from active landmark cache
            dao.deleteLandmark(
                landmark.id
            )
        }

        // Refresh remaining landmarks
        refreshAfterMutation()
    }

    // =====================================
    // RESTORE LANDMARK
    // =====================================

    suspend fun restoreLandmark(
        landmark: DeletedLandmarkEntity
    ): Boolean = operationMutex.withLock {

        // Request restoration from server
        val response = api.restoreLandmark(

            key = BuildConfig.API_KEY,

            id = landmark.landmarkId
        )

        // Verify server response
        check(response.status == "restored") {

            "Landmark restoration failed."
        }

        // Remove from locally deleted list
        dao.deleteDeletedLandmark(
            landmark
        )

        // Fetch restored landmark
        refreshAfterMutation()
    }

    // =====================================
    // REFRESH AFTER SERVER MODIFICATION
    // =====================================

    private suspend fun refreshAfterMutation(): Boolean {

        return try {

            fetchAndCacheLandmarks()

            true

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            false
        }
    }
}