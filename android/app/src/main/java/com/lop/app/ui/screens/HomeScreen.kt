package com.lop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.lop.app.R
import com.lop.app.data.PenaltyCalculator
import com.lop.app.data.RoomLogic
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import com.lop.app.ui.components.Avatar
import com.lop.app.ui.components.HeroBadge
import com.lop.app.ui.components.Pill
import com.lop.app.ui.components.SectionHeader
import com.lop.app.ui.theme.Accent
import com.lop.app.ui.theme.AccentInk
import com.lop.app.ui.theme.AccentSoft
import com.lop.app.ui.theme.Blue
import com.lop.app.ui.theme.BlueSoft
import com.lop.app.ui.theme.CardWhite
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.Line
import com.lop.app.ui.theme.LineSoft
import com.lop.app.ui.theme.Muted
import com.lop.app.ui.theme.Ok
import com.lop.app.ui.theme.OkSoft
import com.lop.app.ui.theme.Warn
import com.lop.app.ui.theme.WarnSoft
import com.lop.app.util.Formats

@Composable
fun HomeScreen(
    rooms: List<Room>,
    nickname: String,
    nowMillis: Long,
    clockOffsetMillis: Long,
    onCreate: () -> Unit,
    onOpenRoom: (Room) -> Unit,
    onJoin: (String, (Room?) -> Unit) -> Unit,
    onRename: (String) -> Unit
) {
    var now by remember { mutableLongStateOf(nowMillis) }
    LaunchedEffect(clockOffsetMillis) {
        while (true) {
            now = System.currentTimeMillis() + clockOffsetMillis
            delay(1_000)
        }
    }

    var joinCode by rememberSaveable { mutableStateOf("") }
    var joinError by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf(nickname) }

    val live = remember(rooms) { rooms.filter { !it.settled }.sortedBy { it.atMillis } }
    val past = remember(rooms) { rooms.filter { it.settled }.sortedByDescending { it.atMillis } }
    val notFoundMsg = stringResource(R.string.join_not_found)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 28.dp)
    ) {
        // 브랜드 바
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Accent))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.app_name), fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(LineSoft)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) { Text("LOP · " + stringResource(R.string.app_version), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Muted) }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .clickable { nameDraft = nickname; renaming = true },
                contentAlignment = Alignment.Center
            ) {
                Text(nickname.take(1), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        // 히어로
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            HeroBadge(stringResource(R.string.hero_badge))
            Spacer(Modifier.height(14.dp))
            Text(
                text = buildAnnotatedString {
                    append(stringResource(R.string.hero_title_1))
                    withStyle(SpanStyle(color = Accent)) { append(stringResource(R.string.hero_title_accent)) }
                    append(stringResource(R.string.hero_title_2))
                },
                fontSize = 34.sp,
                lineHeight = 41.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.2).sp,
                color = Ink
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.hero_desc),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = Muted
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onCreate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text(stringResource(R.string.create_room), fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 진행 중
        SectionHeader(stringResource(R.string.live_rooms), "${live.size}")
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (live.isEmpty()) {
                EmptyCard(stringResource(R.string.no_live_rooms))
            } else {
                live.forEach { room ->
                    RoomCard(room = room, nowMillis = now) { onOpenRoom(room) }
                }
            }
        }

        // 초대 코드
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.75f))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.join_by_code), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = {
                                joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6)
                                joinError = null
                            },
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.join_code_placeholder), fontSize = 13.sp) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onJoin(joinCode) { room ->
                                    if (room == null) {
                                        joinError = notFoundMsg
                                    } else {
                                        joinCode = ""
                                        onOpenRoom(room)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Ink),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text(stringResource(R.string.join_button), fontWeight = FontWeight.Bold)
                        }
                    }
                    if (joinError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(joinError!!, color = Accent, fontSize = 11.5.sp)
                    }
                }
            }
        }

        // 지난 약속
        SectionHeader(stringResource(R.string.past_rooms), "${past.size}")
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (past.isEmpty()) {
                EmptyCard(stringResource(R.string.no_past_rooms))
            } else {
                past.forEach { room ->
                    RoomCard(room = room, nowMillis = now) { onOpenRoom(room) }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.privacy_notice),
            fontSize = 10.5.sp,
            color = Muted,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.app_version),
            fontSize = 10.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.my_nickname)) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(10) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(nameDraft)
                    renaming = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun EmptyCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.55f))
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Muted, fontSize = 12.5.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun RoomCard(room: Room, nowMillis: Long, onClick: () -> Unit) {
    val left = room.atMillis - nowMillis

    val pillText: String
    val pillBg: Color
    val pillFg: Color
    val timeText: String

    when {
        room.settled -> {
            pillText = stringResource(R.string.status_settled); pillBg = LineSoft; pillFg = Muted
            timeText = Formats.date(room.atMillis)
        }
        room.status == RoomStatus.PENDING_AGREEMENT -> {
            pillText = stringResource(R.string.status_pending); pillBg = WarnSoft; pillFg = Warn
            timeText = stringResource(R.string.hs_agreed_ok, room.agreedCount, room.members.size)
        }
        left < 0 -> {
            pillText = stringResource(R.string.hs_late_in_progress); pillBg = AccentSoft; pillFg = AccentInk
            timeText = stringResource(R.string.hs_minutes_elapsed, -left / 60_000)
        }
        left < 3_600_000 -> {
            pillText = stringResource(R.string.hs_starting_soon); pillBg = AccentSoft; pillFg = AccentInk
            timeText = stringResource(R.string.hs_time_left, Formats.countdown(left))
        }
        else -> {
            pillText = stringResource(R.string.hs_scheduled); pillBg = WarnSoft; pillFg = Warn
            timeText = Formats.dayLabel(room.atMillis)
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.clickable { onClick() }.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(pillText, pillBg, pillFg)
                Spacer(Modifier.weight(1f))
                Text(timeText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink)
            }
            Spacer(Modifier.height(8.dp))
            Text(room.title, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
            Spacer(Modifier.height(6.dp))
            Text("📍 ${room.place.name}", fontSize = 12.5.sp, color = Muted)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                room.members.take(4).forEachIndexed { index, member ->
                    Avatar(
                        nickname = member.nickname,
                        index = index,
                        size = 26.dp,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = summaryLine(room, nowMillis),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(LineSoft),
                    contentAlignment = Alignment.Center
                ) { Text("›", color = Muted, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun summaryLine(room: Room, nowMillis: Long): String {
    if (!room.settled && room.status == RoomStatus.PENDING_AGREEMENT) {
        val waiting = room.members.filter { !it.hasAgreed }.map { it.nickname }
        return if (waiting.isEmpty()) {
            stringResource(R.string.hs_all_ok_starting)
        } else {
            stringResource(R.string.hs_penalty_waiting, room.agreedCount, room.members.size, waiting.first())
        }
    }
    if (!room.settled) {
        val uis = RoomLogic.memberUis(room, nowMillis)
        val arrived = uis.count { it.status == com.lop.app.data.MemberStatus.ARRIVED }
        val moving = uis.count { it.status == com.lop.app.data.MemberStatus.MOVING }
        return buildString {
            append(stringResource(R.string.hs_arrived_count, arrived, room.members.size))
            if (moving > 0) {
                append(" · ")
                append(stringResource(R.string.hs_moving_count, moving))
            }
        }
    }
    val settlement = PenaltyCalculator.calculate(room, room.settledAtMillis ?: nowMillis)
    val worst = settlement.rows.maxByOrNull { it.chargedMinutes }
    return when {
        settlement.lateCount > 0 && worst != null ->
            stringResource(R.string.hs_most_late, worst.member.nickname, worst.chargedMinutes)
        settlement.noShowCount > 0 -> stringResource(R.string.hs_no_show_count, settlement.noShowCount)
        else -> stringResource(R.string.hs_all_on_time)
    }
}
