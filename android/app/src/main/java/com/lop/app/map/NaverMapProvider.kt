package com.lop.app.map

import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.naver.maps.geometry.LatLng
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.MapView
import com.naver.maps.map.NaverMap
import com.naver.maps.map.overlay.Align
import com.naver.maps.map.overlay.Marker

/**
 * 국내 지도: 네이버 지도 SDK.
 *
 * - 약속 만들기: [pickable] = true 이면 지도를 눌러 목적지 핀을 찍습니다.
 * - 약속방: 목적지 핀 + 친구들의 마지막 공유 위치 핀(캡션에 "4분 전").
 *
 * 위치 정책: 앱을 열었거나 [내 위치 공유/갱신]을 누른 순간의 좌표만 표시합니다.
 * ACCESS_BACKGROUND_LOCATION 은 사용하지 않습니다.
 */
@Composable
fun NaverMapProvider(
    center: MapLatLng,
    zoom: Double,
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    pickable: Boolean = false,
    onPick: ((MapLatLng) -> Unit)? = null
) {
    val context = LocalContext.current
    var naverMap by remember { mutableStateOf<NaverMap?>(null) }
    val markers = remember { mutableListOf<Marker>() }

    Box(modifier = modifier.background(androidx.compose.ui.graphics.Color(0xFFE9ECE2))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                MapView(context).apply {
                    onCreate(Bundle())
                    onStart()
                    onResume()
                    setOnTouchListener { v, event ->
                        when (event.action) {
                            android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_MOVE -> {
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                        }
                        false
                    }
                    getMapAsync { map ->
                        map.uiSettings.isZoomControlEnabled = false
                        map.uiSettings.isScaleBarEnabled = false
                        map.uiSettings.isLocationButtonEnabled = false
                        map.setOnMapClickListener { _, latLng ->
                            if (pickable) onPick?.invoke(MapLatLng(latLng.latitude, latLng.longitude))
                        }
                        naverMap = map
                    }
                }
            },
            onRelease = { view ->
                runCatching {
                    view.onPause()
                    view.onStop()
                    view.onDestroy()
                }
            }
        )
    }

    // 카메라 이동 + 마커 갱신
    LaunchedEffect(naverMap, center, zoom) {
        naverMap?.moveCamera(CameraUpdate.scrollAndZoomTo(LatLng(center.lat, center.lng), zoom))
    }
    LaunchedEffect(naverMap, pins) {
        val map = naverMap ?: return@LaunchedEffect
        markers.forEach { it.map = null }
        markers.clear()
        pins.forEach { pin ->
            val marker = Marker().apply {
                position = LatLng(pin.lat, pin.lng)
                captionText = pin.label
                setCaptionAligns(Align.Top)
                captionTextSize = 12f
                this.map = map
            }
            markers.add(marker)
        }
    }
}
