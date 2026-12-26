package com.navhud.bridge

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager

/** 监听系统定位, 把车速(m/s)换算成 km/h 回填到 BridgeHub */
class SpeedProvider(context: Context) {

    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    fun start() {
        val provider = when {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> LocationManager.NETWORK_PROVIDER
        }
        lm.requestLocationUpdates(provider, 1000L, 1f, locationListener)
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (location.speed >= 0f) {
                BridgeHub.speedKmh = (location.speed * 3.6).toInt()
            }
        }
    }
}
