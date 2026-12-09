package com.lop.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lop.app.data.model.Room
import com.lop.app.map.DefaultCenter
import com.lop.app.map.MapLatLng
import com.lop.app.map.MapPin
import com.lop.app.map.MapScreen
import com.lop.app.map.MapSizes
import com.lop.app.ui.theme.Accent
import com.lop.app.ui.theme.Blue
import com.lop.app.ui.theme.CardWhite
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.LineSoft
import com.lop.app.ui.theme.Muted
import com.lop.app.ui.theme.Ok
import com.lop.app.util.Formats

/**
 * 약속방 지도 카드.
 *
 * 목적지 핀 + 참여자(친구)들의 "마지막 공유 위치" 핀과 갱신 시각을 함께 보여 줍니다.
 * 지도 자체는 국내면 네이버, 해외면 Google 로 [MapScreen] 이 알아서 고릅니다.
 *
 * [📍 내 위치 공유/갱신] 버튼의 실제 위치 조회는 화면(RoomScreen)이 담당합니다.
 */
@Composable
fun RoomMapCard(
    room: Room,
    nowMillis: Long,
    onShareMyLocation: () -> Unit,
    modifier: Modifier = Modifier,
    sharing: Boolean = false
) {
    val destination = room.place.let { place ->
        val lat = place.lat
        val lng = place.lng
        if (lat != null && lng != null) MapLatLng(lat, lng) else null
    }
    val firstShared = room.members.firstNotNullOfOrNull { member ->
        val lat = member.lastLat
        val lng = member.lastLng
        if (lat != null && lng != null) MapLatLng(lat, lng) else null
    }
    val center = destination ?: firstShared ?: DefaultCenter

    val pins = buildList {
        if (destination != null) {
            add(MapPin(destination.lat, destination.lng, "📍 ${room.place.name}", destination = true))
        }
        room.members.forEach { member ->
            val lat = member.lastLat
            val lng = member.lastLng
            if (lat != null && lng != null) {
                val updated = member.lastLocationUpdatedAtMillis
                val tail = if (updated != null) " · ${Formats.relative(updated, nowMillis)}" else ""
                add(
                    MapPin(
                        lat = lat,
                        lng = lng,
                        label = member.nickname + (if (member.isMe) " (나)" else "") + tail,
                        me = member.isMe
                    )
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardWhite)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("지도", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.width(6.dp))
            Text(
                "목적지 + 친구들의 마지막 위치",
                fontSize = 11.sp,
                color = Muted,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${room.members.count { it.lastLocationUpdatedAtMillis != null }}명 공유",
                fontSize = 10.5.sp,
                color = Muted
            )
        }

        Spacer(Modifier.height(8.dp))

        if (destination == null && firstShared == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MapSizes.card)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LineSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "지도에 표시할 위치가 없어요.\n지도에서 장소를 고르면 여기에 표시됩니다.",
                    fontSize = 12.sp,
                    color = Muted,
                    lineHeight = 18.sp
                )
            }
        } else {
            MapScreen(
                modifier = Modifier.height(MapSizes.card),
                center = center,
                pins = pins,
                zoom = 14f
            )
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            room.members.forEach { member ->
                val updated = member.lastLocationUpdatedAtMillis
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    member.isMe -> Blue
                                    updated != null -> Ok
                                    else -> Color(0xFFC9C3B7)
                                }
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        member.nickname + if (member.isMe) " (나)" else "",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (updated != null) "마지막 위치 · ${Formats.relative(updated, nowMillis)}" else "위치 공유 전",
                        fontSize = 10.5.sp,
                        color = Muted
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(if (sharing) LineSoft else Color(0xFFE8EEFF))
                .clickable(enabled = !sharing) { onShareMyLocation() }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (sharing) "📍 위치 확인 중…" else "📍 내 위치 공유/갱신",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (sharing) Muted else Blue
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "위치는 앱을 열었거나 이 버튼을 누른 순간에만 갱신돼요. 24시간 추적은 하지 않습니다.",
            fontSize = 10.sp,
            color = Muted,
            lineHeight = 14.sp
        )
    }
}

/** 목적지 핀과 같은 강조색 (다른 화면에서 재사용). */
val DestinationAccent = Accent
