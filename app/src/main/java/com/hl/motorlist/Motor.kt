package com.hl.motorlist

data class Motor(
    val id: Int,
    val sn: String,          // Moved to match CSV Column 1
    val section: String,     // Match CSV Column 2
    val subSection: String,  // Match CSV Column 3
    val description: String, // Match CSV Column 4
    val tagNo: String,       // Match CSV Column 5
    val kw: String,
    val startingMode: String,
    val cableSpec: String,
    val startingPoint: String,
    val mounting: String,
    val speedRpm: String,
    val frame: String,
    val bearingDE: String,
    val bearingNDE: String,
    val voltage: String,
    val current: String,
    val make: String
)