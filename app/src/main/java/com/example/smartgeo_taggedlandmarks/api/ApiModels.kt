package com.example.smartgeo_taggedlandmarks.api

// Landmark details
data class Landmark(
    val id: Int,
//    val title: String,
    val title: String?,
    val lat: Double,
    val lon: Double,
    val image: String?,
    val is_active: Int,
    val visit_count: Int,
    val avg_distance: Double,
    val score: Double
)

// Visit request
data class VisitRequest(
    val landmark_id: Int,
    val user_lat: Double,
    val user_lon: Double
)

// Initial visit response
data class VisitResponse(
    val job_id: Int,
    val status: String
)

// Background job status
data class JobStatusResponse(
    val job_id: Int,
    val status: String,
    val distance: Double? = null,
    val error: String? = null
)

// Create landmark response
data class CreateLandmarkResponse(
    val id: String
)

// Delete and restore response
data class StatusResponse(
    val status: String
)

// API error response
data class ErrorResponse(
    val error: String
)