package com.lop.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 도착 인증용 위치 조회.
 * - 앱이 화면에 떠 있을 때, [도착 인증하기]를 누른 순간에만 위치를 요청합니다.
 * - 백그라운드 위치 권한(ACCESS_BACKGROUND_LOCATION)은 선언하지 않습니다.
 */
class LocationHelper(private val context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? = suspendCancellableCoroutine { continuation ->
        if (!hasPermission()) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location -> if (continuation.isActive) continuation.resume(location) }
            .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
    }
}
