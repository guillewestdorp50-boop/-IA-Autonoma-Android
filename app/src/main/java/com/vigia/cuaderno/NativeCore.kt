package com.vigia.cuaderno

object NativeCore {
    init { System.loadLibrary("vigia_core") }
    external fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double
    external fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double
}
