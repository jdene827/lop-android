package com.lop.app.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lop.app.ui.theme.LineSoft
import com.lop.app.ui.theme.Muted

/**
 * 앱 공통 지도 컴포저블.
 *
 * 국내/해외를 자동으로 나눠 그립니다.
 *  - 한국 좌표 또는 한국어 기기 → [NaverMapProvider]
 *  - 그 외(해외 좌표/비한국어 기기) → [GoogleMapProvider]
 *  - 두 키가 모두 없으면 안내 카드(앱은 그대로 동작)
 *
 * 약속 만들기에서는 [pickable] = true 로 지도를 눌러 목적지 핀을 찍고,
 * 약속방에서는 목적지 + 친구들의 마지막 공유 위치 핀을 함께 보여 줍니다.
 */
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    center: MapLatLng,
    pins: List<MapPin> = emptyList(),
    zoom: Float = 15f,
    pickable: Boolean = false,
    onPick: ((MapLatLng) -> Unit)? = null
) {
    val configuration = LocalConfiguration.current
    val locale = MapProviders.localeOf(configuration)
    val provider = MapProviders.resolve(center, locale)
    val shape = Modifier.clip(RoundedCornerShape(18.dp))

    when (provider) {
        MapProviderType.NAVER -> NaverMapProvider(
            center = center,
            zoom = zoom.toDouble(),
            pins = pins,
            modifier = modifier.then(shape),
            pickable = pickable,
            onPick = onPick
        )

        MapProviderType.GOOGLE -> GoogleMapProvider(
            center = center,
            zoom = zoom,
            pins = pins,
            modifier = modifier.then(shape),
            pickable = pickable,
            onPick = onPick
        )

        null -> MapPlaceholder(modifier.then(shape), pins)
    }
}

@Composable
private fun MapPlaceholder(modifier: Modifier, pins: List<MapPin>) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LineSoft),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text("🗺️", fontSize = 22.sp)
            Text(
                "지도 API 키를 설정하면 지도가 표시됩니다",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Muted
            )
            Text(
                if (pins.isEmpty()) "README 의 '지도 설정' 을 참고하세요."
                else "핀 ${pins.size}개 · README 의 '지도 설정' 을 참고하세요.",
                fontSize = 10.sp,
                color = Muted
            )
        }
    }
}

/** 지도 높이 프리셋 (카드 안에서 쓰기 좋은 크기). 크게 확장됨. */
object MapSizes {
    val card = 260.dp
    val picker = 360.dp
    val full = 440.dp
}

/** 목적지 핀이 없을 때 기본으로 보여 줄 좌표(서울 시청). */
val DefaultCenter = MapLatLng(37.5665, 126.9780)

/** 지도 배경색(로딩 중). */
val MapCanvasColor = Color(0xFFE9ECE2)

/** 지도 위에 얹는 안내 배지 색. */
val MapBadgeColor = Color(0xCC17170F)

/** 지도가 차지하는 영역을 채우는 기본 모디파이어. */
val FillMap: Modifier = Modifier.fillMaxSize()
