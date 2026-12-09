package com.lop.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.lop.app.location.LocationHelper

/**
 * 해외 지도: Google Maps SDK (maps-compose).
 *
 * 국내 약속은 [NaverMapProvider] 를 쓰고, 해외 좌표(또는 비한국어 기기)는 이 제공자로 그립니다.
 * 네이버 키가 없거나 해외에서 네이버 지도가 표시되지 않는 경우의 폴백이기도 합니다.
 */
@Composable
fun GoogleMapProvider(
    center: MapLatLng,
    zoom: Float,
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    pickable: Boolean = false,
    onPick: ((MapLatLng) -> Unit)? = null
) {
    val context = LocalContext.current
    val helper = remember(context) { LocationHelper(context) }
    val hasPermission = remember(context) { helper.hasPermission() }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(center.lat, center.lng), zoom)
    }

    LaunchedEffect(center) {
        cameraPositionState.position = CameraPosition.fromLatLngZoom(LatLng(center.lat, center.lng), zoom)
    }

    val view = LocalView.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Press -> {
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            PointerEventType.Release,
                            PointerEventType.Exit -> {
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                            else -> Unit
                        }
                    }
                }
            }
    ) {
        GoogleMap(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(
                isMyLocationEnabled = hasPermission
            ),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = hasPermission,
                mapToolbarEnabled = false
            ),
            onMapClick = { latLng ->
                if (pickable) onPick?.invoke(MapLatLng(latLng.latitude, latLng.longitude))
            }
        ) {
            pins.forEach { pin ->
                key(pin.lat, pin.lng, pin.label) {
                    val position = remember(pin.lat, pin.lng) { LatLng(pin.lat, pin.lng) }
                    Marker(
                        state = remember { MarkerState(position = position) },
                        title = pin.label,
                        icon = BitmapDescriptorFactory.defaultMarker(
                            when {
                                pin.destination -> BitmapDescriptorFactory.HUE_RED
                                pin.me -> BitmapDescriptorFactory.HUE_AZURE
                                else -> BitmapDescriptorFactory.HUE_GREEN
                            }
                        )
                    )
                }
            }
        }
    }
}

/** 지도 위 오버레이(모드를 표시할 때 사용). */
val MapOverlayColor = Color(0xCC17170F)
