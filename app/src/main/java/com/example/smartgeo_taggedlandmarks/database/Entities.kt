package com.example.smartgeo_taggedlandmarks.database

import androidx.room.Entity
import androidx.room.PrimaryKey

// Cached landmarks
@Entity(tableName = "landmarks")
data class LandmarkEntity(
    @PrimaryKey
    val id: Int,
    val title: String,
    val lat: Double,
    val lon: Double,
    val image: String?,
    val is_active: Int,
    val visit_count: Int,
    val avg_distance: Double,
    val score: Double
)

// Completed visit history
@Entity(tableName = "visit_history")
data class VisitHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val landmarkId: Int,
    val landmarkTitle: String,
    val visitTime: Long,
    val distance: Double
)

// Offline visits and pending background jobs
@Entity(tableName = "pending_visits")
data class PendingVisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val landmarkId: Int,
    val landmarkTitle: String,
    val userLat: Double,
    val userLon: Double,
    val visitTime: Long,
    val jobId: Int? = null,
    val status: String = "queued"
)

// Deleted landmarks for restoration
@Entity(tableName = "deleted_landmarks")
data class DeletedLandmarkEntity(
    @PrimaryKey
    val landmarkId: Int,
    val title: String,
    val deletedAt: Long
)