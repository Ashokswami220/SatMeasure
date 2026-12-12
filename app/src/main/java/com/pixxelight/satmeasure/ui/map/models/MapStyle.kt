package com.pixxelight.satmeasure.ui.map.models

import com.google.maps.android.compose.MapType

data class MapStyleOption(
    val id: String,
    val name: String,
    val mapType: MapType,
    val imageRes: Int
)
