package com.example.smartgeo_taggedlandmarks.repository

import android.content.Context
import com.example.smartgeo_taggedlandmarks.database.AppDatabase
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.database.PendingVisitEntity
import com.example.smartgeo_taggedlandmarks.worker.VisitWorkScheduler

class VisitRepository(context: Context) {

    private val appContext = context.applicationContext

    private val database =
        AppDatabase.getDatabase(appContext)

    private val dao = database.appDao()

    // Observe completed visit history
    val visitHistory = dao.getVisitHistory()

    // Observe queued, pending and failed visits
    val pendingVisits = dao.observePendingVisits()

    // =====================================
    // QUEUE A NEW LANDMARK VISIT
    // =====================================

    suspend fun queueVisit(
        landmark: LandmarkEntity,
        userLatitude: Double,
        userLongitude: Double
    ): Long {

        // Validate user latitude
        require(userLatitude in -90.0..90.0) {

            "Invalid user latitude."
        }

        // Validate user longitude
        require(userLongitude in -180.0..180.0) {

            "Invalid user longitude."
        }

        // Validate landmark status
        require(landmark.is_active == 1) {

            "This landmark is no longer active."
        }

        // Create local pending visit
        val pendingVisit = PendingVisitEntity(

            landmarkId = landmark.id,

            landmarkTitle = landmark.title,

            userLat = userLatitude,

            userLon = userLongitude,

            visitTime = System.currentTimeMillis(),

            jobId = null,

            status = "queued"
        )

        // Save visit locally before contacting server
        val localVisitId =
            dao.insertPendingVisit(pendingVisit)

        // Schedule background visit processing
        VisitWorkScheduler.schedule(appContext)

        return localVisitId
    }

    // =====================================
    // RECOVER UNFINISHED VISITS
    // =====================================

    suspend fun resumePendingVisits() {

        val unfinishedVisits =
            dao.getPendingVisits()

        if (unfinishedVisits.isNotEmpty()) {

            VisitWorkScheduler.schedule(appContext)
        }
    }
}