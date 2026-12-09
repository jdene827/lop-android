package com.lop.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lop.app.data.MemberStatus
import com.lop.app.data.RoomLogic
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyWhat
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import com.lop.app.location.LocationHelper
import com.lop.app.ui.components.AdBanner
import com.lop.app.ui.components.Avatar
import com.lop.app.ui.components.IconChip
import com.lop.app.ui.components.PenaltyEditor
import com.lop.app.ui.components.RoomMapCard
import com.lop.app.ui.components.TopBar
import com.lop.app.ui.theme.Accent
import com.lop.app.ui.theme.AccentInk
import com.lop.app.ui.theme.AccentSoft
import com.lop.app.ui.theme.Bg
import com.lop.app.ui.theme.Blue
import com.lop.app.ui.theme.BlueSoft
import com.lop.app.ui.theme.CardWhite
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.LineSoft
import com.lop.app.ui.theme.Muted
import com.lop.app.ui.theme.Ok
import com.lop.app.ui.theme.OkSoft
import com.lop.app.ui.theme.Warn
import com.lop.app.ui.theme.WarnSoft
import com.lop.app.util.Formats
import com.lop.app.util.GeoUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun RoomScreen(
    room: Room,
    nowMillis: Long,
    clockOffsetMillis: Long,
    isDemo: Boolean,
    onBack: () -> Unit,
    onCheckIn: (Int?) -> Unit,
    onSettle: () -> Unit,
    onAdvance: (Int) -> Unit,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onKakaoInvite: () -> Unit,
    onAgree: () -> Unit,
    onSimulateFriendsAgree: () -> Unit,
    onShareMyLocation: (Double, Double) -> Unit,
    onUpdatePenalty: (Penalty) -> Unit,
    onOpenSettlement: () -> Unit
) {
    var now by remember { mutableLongStateOf(nowMillis) }
    LaunchedEffect(room.id, clockOffsetMillis) {
        while (true) {
            now = System.currentTimeMillis() + clockOffsetMillis
            delay(1_000)
        }
    }

    val context = LocalContext.current
    val helper = remember(context) { LocationHelper(context) }
    val scope = rememberCoroutineScope()

    var simMode by rememberSaveable { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    var sharingLocation by remember { mutableStateOf(false) }
    var editingPenalty by remember { mutableStateOf(false) }

    val pending = room.status == RoomStatus.PENDING_AGREEMENT && !room.settled
    val me = room.me()
    val myAgreed = me?.hasAgreed == true
    val myArrived = me?.arrivedAtMillis != null
    val remaining = room.atMillis - now
    val isLate = remaining < 0
    val uis = RoomLogic.memberUis(room, now)
    val arrived = uis.count { it.status == MemberStatus.ARRIVED }

    val doRealCheckIn: () -> Unit = {
        scope.launch {
            val location = helper.currentLocation()
            if (location == null) {
                message = "위치를 가져오지 못했어요. 잠시 후 다시 시도해 주세요."
            } else {
                val lat = room.place.lat
                val lng = room.place.lng
                val distance = if (lat != null && lng != null) {
                    GeoUtils.distanceMeters(lat, lng, location.latitude, location.longitude)
                } else null
                if (distance != null && distance > 300) {
                    message = "아직 ${distance}m 남았어요. 300m 안에서 인증할 수 있어요."
                    onCheckIn(distance)
                } else {
                    message = null
                    onCheckIn(distance)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) doRealCheckIn()
        else message = "위치 권한이 거부됐어요. 설정에서 허용하거나 시뮬레이션을 켜 주세요."
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                sharingLocation = true
                val location = helper.currentLocation()
                sharingLocation = false
                if (location == null) {
                    message = "위치를 가져오지 못했어요. 잠시 후 다시 시도해 주세요."
                } else {
                    onShareMyLocation(location.latitude, location.longitude)
                    message = "내 마지막 위치를 친구들에게 공유했어요."
                }
            }
        } else {
            message = "위치 권한을 허용해야 내 위치를 공유할 수 있어요."
        }
    }

    val shareMyLocation: () -> Unit = {
        if (simMode) {
            // 데모: 목적지 주변의 그럴듯한 위치를 만들어 공유합니다.
            val baseLat = room.place.lat ?: 37.5446
            val baseLng = room.place.lng ?: 127.0557
            val lat = baseLat + (Random.nextDouble() - 0.5) * 0.01
            val lng = baseLng + (Random.nextDouble() - 0.5) * 0.01
            onShareMyLocation(lat, lng)
            message = "시뮬레이션 위치를 공유했어요 (데모)"
        } else if (!helper.hasPermission()) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            scope.launch {
                sharingLocation = true
                val location = helper.currentLocation()
                sharingLocation = false
                if (location == null) {
                    message = "위치를 가져오지 못했어요. 잠시 후 다시 시도해 주세요."
                } else {
                    onShareMyLocation(location.latitude, location.longitude)
                    message = "내 마지막 위치를 친구들에게 공유했어요."
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 124.dp)
        ) {
            TopBar(
                title = "${Formats.dayLabel(room.atMillis)} 약속",
                onBack = onBack,
                actions = { IconChip("🔗") { onCopyInvite() } }
            )

            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    room.title,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("🗓 ${Formats.dateTime(room.atMillis)}", fontSize = 12.5.sp, color = Muted)
                    Spacer(Modifier.width(12.dp))
                    Text("👥 ${room.members.size}명", fontSize = 12.5.sp, color = Muted)
                }
            }

            // ---- 상태 카드: 벌칙 합의 대기 / 진행 중 ----
            if (pending) {
                PendingAgreementCard(room = room, now = now)
            } else {
                CountdownCard(room = room, now = now, arrived = arrived, isLate = isLate, remaining = remaining)
            }

            // ---- 장소 + 초대 ----
            Row(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardWhite)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(BlueSoft),
                    contentAlignment = Alignment.Center
                ) { Text("📍", fontSize = 14.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(room.place.name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    if (room.place.address.isNotBlank()) {
                        Text(room.place.address, fontSize = 11.5.sp, color = Muted, maxLines = 1)
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(LineSoft)
                        .clickable { onCopyInvite() }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(room.code, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Muted)
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---- 지도: 목적지 + 친구들의 마지막 위치 ----
            RoomMapCard(
                room = room,
                nowMillis = now,
                onShareMyLocation = shareMyLocation,
                sharing = sharingLocation,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF4E3B8))
                        .clickable { onShareInvite() }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isKo) "📤 초대장 공유하기" else "📤 Share Invite", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardWhite)
                        .clickable { onCopyInvite() }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isKo) "🔗 링크" else "🔗 Copy Link", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
            }

            Spacer(Modifier.height(12.dp))
            AdBanner(Modifier.padding(horizontal = 18.dp))

            // ---- 벌칙 + 전원 OK 현황 ----
            val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (pending) (if (isKo) "벌칙 합의" else "Penalty Agreement") else (if (isKo) "참가자" else "Participants"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    when {
                        room.settled -> if (isKo) "$arrived/${room.members.size} 도착" else "$arrived/${room.members.size} arrived"
                        pending -> "OK ${room.agreedCount}/${room.members.size}"
                        else -> if (isKo) "$arrived/${room.members.size} 도착" else "$arrived/${room.members.size} arrived"
                    },
                    fontSize = 12.sp,
                    color = Muted,
                    fontWeight = FontWeight.Bold
                )
            }

            // 벌칙 요약 카드 (+ 수정 버튼)
            PenaltySummaryCard(
                room = room,
                pending = pending,
                onEdit = { editingPenalty = true }
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (simMode) Blue else Ok)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    if (simMode) "시뮬레이션 위치 · 인증 시 목적지 반경 300m로 체크인"
                    else "실제 GPS · 인증을 누르면 현재 위치를 확인합니다",
                    fontSize = 11.5.sp,
                    color = Muted
                )
            }

            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                uis.forEach { ui ->
                    MemberRow(
                        ui = ui,
                        index = room.members.indexOf(ui.member),
                        pending = pending,
                        agreed = ui.member.hasAgreed
                    )
                }
            }

            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    message!!,
                    color = AccentInk,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
            }

            // 데모 도구
            if (isDemo) {
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toolsOpen = !toolsOpen }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("테스트용 데모 도구", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted, modifier = Modifier.weight(1f))
                        Text(if (toolsOpen) "⌃" else "⌄", fontSize = 13.sp, color = Muted)
                    }
                    if (toolsOpen) {
                        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("시뮬레이션 위치 사용", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = simMode,
                                    onCheckedChange = { simMode = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = Blue)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                SmallButton("👍 친구들 OK") { onSimulateFriendsAgree() }
                                SmallButton("⏱ 5분 진행") { onAdvance(5) }
                                SmallButton("⏱ 30분 진행") { onAdvance(30) }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                SmallButton("🏁 지금 정산") { onSettle() }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "친구들 OK 를 누르면 전원 동의 상태를 바로 볼 수 있어요. 시간 진행 버튼은 데모 전용입니다.",
                                fontSize = 10.5.sp,
                                color = Muted,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "위치는 앱을 연 동안, 도착 인증이나 [내 위치 공유] 를 누를 때만 확인합니다.\n백그라운드 위치 추적은 사용하지 않습니다.",
                fontSize = 10.5.sp,
                color = Muted,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "LOP v0.0.06 (0006)",
                fontSize = 10.sp,
                color = Muted,
                modifier = Modifier.padding(horizontal = 22.dp)
            )
        }

        // ---- 하단 액션 ----
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Bg)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
            when {
                room.settled -> Button(
                    onClick = onOpenSettlement,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink)
                ) { Text(if (isKo) "🏆 정산 결과 보기" else "🏆 View Settlement Results", fontWeight = FontWeight.Bold) }

                pending && !myAgreed -> {
                    Column {
                        Button(
                            onClick = onAgree,
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) { Text(if (isKo) "👍 이 벌칙에 OK" else "👍 OK, Accept Penalty", fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (isKo) "전원 OK 하면 카운트다운이 시작됩니다 · ${room.agreedCount}/${room.members.size} 완료"
                            else "Countdown starts when all agree · ${room.agreedCount}/${room.members.size} completed",
                            fontSize = 10.5.sp,
                            color = Muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                pending -> Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ok)
                ) {
                    Text(
                        if (isKo) "OK 완료 · 친구들을 기다리는 중 (${room.agreedCount}/${room.members.size})"
                        else "OK Completed · Waiting for friends (${room.agreedCount}/${room.members.size})",
                        fontWeight = FontWeight.Bold
                    )
                }

                myArrived -> Button(
                    onClick = onSettle,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink)
                ) { Text(if (isKo) "🏁 정산하고 결과 보기" else "🏁 Settle & View Results", fontWeight = FontWeight.Bold) }

                else -> Button(
                    onClick = {
                        if (simMode) onCheckIn(30 + Random.nextInt(120))
                        else if (!helper.hasPermission()) permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        else doRealCheckIn()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) { Text(if (isKo) "📍 도착 인증하기" else "📍 Verify Arrival", fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (editingPenalty) {
        PenaltyEditDialog(
            initial = room.penalty,
            memberCount = room.members.size,
            onDismiss = { editingPenalty = false },
            onSave = { penalty ->
                editingPenalty = false
                onUpdatePenalty(penalty)
                message = "벌칙을 수정했어요. 친구들의 OK 가 초기화되어 다시 전원 OK 를 받습니다."
            }
        )
    }
}

@Composable
private fun PendingAgreementCard(room: Room, now: Long) {
    Box(
        modifier = Modifier
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(WarnSoft)
            .border(1.dp, Color(0xFFF0D9A8), RoundedCornerShape(26.dp))
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⏳ 벌칙 합의 대기", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Warn, letterSpacing = 0.6.sp)
                Spacer(Modifier.weight(1f))
                Text("OK ${room.agreedCount}/${room.members.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Warn)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "친구 전원이 이 벌칙에 OK 하면\n카운트다운이 시작됩니다",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 27.sp,
                letterSpacing = (-0.6).sp,
                color = Ink
            )
            Spacer(Modifier.height(10.dp))
            Text(
                room.penalty.summary() + "\n" +
                    room.penalty.planLine(room.members.size) +
                    if (room.penalty.ruleText().isNotBlank()) "\n" + room.penalty.ruleText() else "",
                fontSize = 12.sp,
                color = Ink.copy(alpha = 0.72f),
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(12.dp))
            ProgressBar(
                fraction = if (room.members.isEmpty()) 0f else room.agreedCount.toFloat() / room.members.size,
                track = Color(0x33C07A00)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "약속 ${Formats.time(room.atMillis)} · 지금 ${Formats.time(now)}",
                fontSize = 10.5.sp,
                color = Warn
            )
        }
    }
}

@Composable
private fun CountdownCard(room: Room, now: Long, arrived: Int, isLate: Boolean, remaining: Long) {
    Box(
        modifier = Modifier
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Ink)
            .padding(20.dp)
    ) {
        Column {
            Text(
                if (isLate) "지각 경과" else "약속까지 남은 시간",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.55f),
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = (if (isLate) "-" else "") + Formats.countdown(remaining),
                fontSize = 50.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
                color = if (isLate) Color(0xFFFF6A44) else Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (remaining >= 0) {
                    "${Formats.time(room.atMillis)} 마감 · ${formattedMinutes(remaining)} 남음"
                } else {
                    "${Formats.time(room.atMillis)} 마감 · ${formattedMinutes(-remaining)} 지났어요"
                },
                fontSize = 12.5.sp,
                color = Color.White.copy(alpha = 0.62f)
            )
            Spacer(Modifier.height(16.dp))
            ProgressBar(
                fraction = progressFraction(room, now),
                track = Color.White.copy(alpha = 0.14f)
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    "$arrived/${room.members.size}명 도착",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${Formats.time(room.atMillis)} 마감",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
private fun PenaltySummaryCard(room: Room, pending: Boolean, onEdit: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AccentSoft),
                contentAlignment = Alignment.Center
            ) { Text("⚖️", fontSize = 14.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(room.penalty.summary(), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    room.penalty.planLine(room.members.size) +
                        if (room.penalty.what == PenaltyWhat.FINE) " · 유예 ${room.graceMinutes}분" else "",
                    fontSize = 11.sp,
                    color = Muted
                )
                if (room.penalty.ruleText().isNotBlank()) {
                    Text(
                        room.penalty.ruleText(),
                        fontSize = 10.5.sp,
                        color = Muted,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (pending) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LineSoft)
                        .clickable { onEdit() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("✏️ 수정", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
            }
        }
    }
}

@Composable
private fun MemberRow(ui: com.lop.app.data.MemberUi, index: Int, pending: Boolean, agreed: Boolean) {
    val (statusText, statusColor) = when (ui.status) {
        MemberStatus.ARRIVED -> "도착" to Ok
        MemberStatus.MOVING -> (if (ui.member.isMe) "대기" else "이동 중") to Warn
        MemberStatus.MISSING -> "미도착" to Muted
    }

    val meta = when {
        pending -> if (agreed) "벌칙 OK 완료" else "아직 OK 전"
        ui.status == MemberStatus.ARRIVED -> "${Formats.lateLabel(ui.lateMinutes)} · ${Formats.time(ui.arrivedAtMillis ?: 0L)}"
        ui.status == MemberStatus.MOVING -> if (ui.member.isMe) {
            val d = ui.member.lastDistanceMeters
            if (d != null) "도착 인증 대기 · 현재 ${GeoUtils.label(d)}" else "도착 인증을 눌러 주세요"
        } else {
            "이동 중 · ${GeoUtils.label(ui.distanceMeters ?: 0)} 남음"
        }
        else -> "미체크인"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(nickname = ui.member.nickname, index = index, size = 36.dp, fontSize = 13.sp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ui.member.nickname, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (ui.member.isMe) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(BlueSoft)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) { Text("나", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Blue) }
                }
            }
            Text(meta, fontSize = 11.5.sp, color = Muted)
        }

        if (pending) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (agreed) OkSoft else LineSoft)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    if (agreed) "OK 완료" else "대기 중",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (agreed) Ok else Muted
                )
            }
        } else {
            Text(statusText, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = statusColor)
        }
    }
}

@Composable
private fun PenaltyEditDialog(
    initial: Penalty,
    memberCount: Int,
    onDismiss: () -> Unit,
    onSave: (Penalty) -> Unit
) {
    var penalty by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(24.dp))
                .background(Bg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("✏️ 벌칙 수정", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "누구에게 · 무엇을을 바꿀 수 있어요. 저장하면 친구들의 OK 가 초기화됩니다.",
                fontSize = 11.sp,
                color = Muted,
                lineHeight = 15.sp
            )
            Spacer(Modifier.height(10.dp))
            PenaltyEditor(penalty = penalty, memberCount = memberCount, onChange = { penalty = it })
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = Accent, fontSize = 11.5.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("취소") }
                Button(
                    onClick = {
                        when {
                            penalty.what == PenaltyWhat.CUSTOM && penalty.customTitle.isBlank() ->
                                error = "벌칙 제목을 입력해 주세요."
                            penalty.what == PenaltyWhat.PRESET && penalty.presetTitle.isBlank() ->
                                error = "프리셋 벌칙 제목을 입력해 주세요."
                            penalty.what == PenaltyWhat.FINE && penalty.finePer10Min <= 0 ->
                                error = "10분당 벌금 금액을 입력해 주세요."
                            penalty.what == PenaltyWhat.TREAT && penalty.treatLabel.isBlank() ->
                                error = "한턱 쏘기 항목 이름을 입력해 주세요."
                            else -> onSave(penalty)
                        }
                    },
                    modifier = Modifier.weight(1.6f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) { Text("저장 · OK 다시 받기", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, track: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Accent)
        )
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 8.dp)
    ) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

private fun progressFraction(room: Room, nowMillis: Long): Float {
    val start = if (room.createdAtMillis > 0) room.createdAtMillis else room.atMillis - 3_600_000L
    val span = (room.atMillis - start).coerceAtLeast(60_000L)
    return ((nowMillis - start).toFloat() / span).coerceIn(0f, 1f)
}

private fun formattedMinutes(millis: Long): String {
    val minutes = millis / 60_000L
    return if (minutes >= 60) "${minutes / 60}시간 ${minutes % 60}분" else "${minutes}분"
}
