package com.pixxelight.satmeasure.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class MeasurementRecord(
    var id: String = "",
    var userId: String = "",
    var name: String = "",
    var timestamp: Long = 0L,
    var areaSqMeters: Double = 0.0,
    var perimeterMeters: Double = 0.0,
    var centerPoint: PointData? = null,
    var points: List<PointData> = emptyList(),
    var mapStyleId: String = "satellite_streets",
    var unitId: String = "square_meter",
    var thumbnailBase64: String = "",
    var shareToken: String = ""
)

@Keep
@IgnoreExtraProperties
data class PointData(
    var lat: Double = 0.0,
    var lng: Double = 0.0
)
