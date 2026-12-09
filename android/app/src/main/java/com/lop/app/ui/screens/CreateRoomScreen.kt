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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lop.app.CreateRoomInput
import com.lop.app.R
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyWhat
import com.lop.app.data.model.Place
import com.lop.app.location.LocationHelper
import com.lop.app.map.DefaultCenter
import com.lop.app.map.MapLatLng
import com.lop.app.map.MapPin
import com.lop.app.map.MapScreen
import com.lop.app.map.MapSizes
import com.lop.app.ui.components.Avatar
import com.lop.app.ui.components.FieldLabel
import com.lop.app.ui.components.PenaltyEditor
import com.lop.app.ui.components.TopBar
import com.lop.app.ui.theme.Accent
import com.lop.app.ui.theme.AccentInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lop.app.ui.theme.AccentSoft
import com.lop.app.ui.theme.Ink
import com.lop.app.ui.theme.Ink2
import com.lop.app.ui.theme.Line
import com.lop.app.ui.theme.Muted
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

internal val menus = listOf(
    "아메리카노" to 4500,
    "카페라떼" to 5000,
    "아이스티" to 4000,
    "생맥주" to 5000
)

internal val prizes = listOf(
    "다음 모임 커피 쏘기",
    "노래방 1곡",
    "10,000원 벌금",
    "SNS 프로필 1일 변경"
)

@Composable
fun CreateRoomScreen(
    onBack: () -> Unit,
    onCreate: (CreateRoomInput) -> Unit
) {
    val defaultDate = remember { LocalDateTime.now().plusHours(1) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }

    var title by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(defaultDate.format(dateFmt)) }
    var timeText by rememberSaveable { mutableStateOf(defaultDate.format(timeFmt)) }
    var customPlace by rememberSaveable { mutableStateOf("") }
    var pickedLat by remember { mutableStateOf<Double?>(null) }
    var pickedLng by remember { mutableStateOf<Double?>(null) }
    var penalty by remember { mutableStateOf(Penalty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val searchFailedText = stringResource(R.string.search_failed)

    val friends = remember { mutableStateListOf<String>() }
    var friendDraft by remember { mutableStateOf("") }

    val code = remember { generateInviteCode() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val helper = remember(context) { LocationHelper(context) }
    val scope = rememberCoroutineScope()
    var myLocation by remember { mutableStateOf<MapLatLng?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val loc = helper.currentLocation()
                if (loc != null) myLocation = MapLatLng(loc.latitude, loc.longitude)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!helper.hasPermission()) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            val loc = helper.currentLocation()
            if (loc != null) myLocation = MapLatLng(loc.latitude, loc.longitude)
        }
    }

    val defaultPickedLocation = stringResource(R.string.picked_location_map)
    val destination: MapLatLng? = if (pickedLat != null && pickedLng != null) MapLatLng(pickedLat!!, pickedLng!!) else null
    val mapCenter: MapLatLng = destination ?: myLocation ?: DefaultCenter
    val mapPins: List<MapPin> = destination?.let {
        listOf(MapPin(it.lat, it.lng, "📍 " + customPlace.ifBlank { defaultPickedLocation }, destination = true))
    } ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 32.dp)
    ) {
        TopBar(title = stringResource(R.string.create_room_title), onBack = onBack)

        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; error = null },
                label = { Text(stringResource(R.string.room_name)) },
                placeholder = { Text(stringResource(R.string.room_name_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.date_time))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it; error = null },
                    label = { Text(stringResource(R.string.date)) },
                    placeholder = { Text("2026-12-05") },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it; error = null },
                    label = { Text(stringResource(R.string.time)) },
                    placeholder = { Text("19:30") },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.meeting_place), stringResource(R.string.tap_map_pin))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.search_place_hint), fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val q = searchQuery.trim()
                        if (q.isNotEmpty()) {
                            searching = true
                            scope.launch {
                                val results = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val coder = android.location.Geocoder(context, java.util.Locale.getDefault())
                                        @Suppress("DEPRECATION")
                                        coder.getFromLocationName(q, 1)
                                    }.getOrNull()
                                }
                                searching = false
                                if (!results.isNullOrEmpty()) {
                                    val addr = results[0]
                                    pickedLat = addr.latitude
                                    pickedLng = addr.longitude
                                    customPlace = addr.featureName ?: addr.getAddressLine(0) ?: q
                                    error = null
                                } else {
                                    error = searchFailedText
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(if (searching) stringResource(R.string.searching) else stringResource(R.string.search), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val loc = helper.currentLocation()
                            if (loc != null) {
                                pickedLat = loc.latitude
                                pickedLng = loc.longitude
                                customPlace = defaultPickedLocation
                                error = null
                            } else {
                                error = searchFailedText
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(stringResource(R.string.current_location), fontWeight = FontWeight.Bold, color = Ink)
                }
            }

            Spacer(Modifier.height(10.dp))
            MapScreen(
                modifier = Modifier.height(MapSizes.picker),
                center = mapCenter,
                zoom = 15f,
                pickable = true,
                pins = mapPins,
                onPick = { latLng ->
                    pickedLat = latLng.lat
                    pickedLng = latLng.lng
                    if (customPlace.isBlank()) customPlace = defaultPickedLocation
                    error = null
                }
            )
            Text(
                stringResource(R.string.map_pin_guide),
                fontSize = 11.sp,
                color = Muted,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customPlace,
                onValueChange = { customPlace = it },
                label = { Text(stringResource(R.string.place_name)) },
                placeholder = { Text(stringResource(R.string.place_name_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (pickedLat == null) {
                Text(
                    stringResource(R.string.no_map_coord_guide),
                    fontSize = 11.sp,
                    color = Muted,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
            }

            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.friends_title), stringResource(R.string.friends_guide))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                friends.forEachIndexed { index, name ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .border(1.dp, Line, RoundedCornerShape(50))
                            .padding(start = 4.dp, end = 8.dp, top = 3.dp, bottom = 3.dp)
                    ) {
                        Avatar(nickname = name, index = index, size = 24.dp, fontSize = 10.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "✕",
                            fontSize = 10.sp,
                            color = Muted,
                            modifier = Modifier.clickable { friends.removeAt(index) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = friendDraft,
                    onValueChange = { friendDraft = it },
                    placeholder = { Text(stringResource(R.string.friend_nickname), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val name = friendDraft.trim()
                        if (name.isNotEmpty() && friends.size < 8 && friends.none { it == name }) {
                            friends.add(name)
                        }
                        friendDraft = ""
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    modifier = Modifier.height(52.dp)
                ) { Text(stringResource(R.string.add), fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.penalty_step_what), stringResource(R.string.penalty_guide))
            PenaltyEditor(
                penalty = penalty,
                memberCount = 1 + friends.size,
                onChange = { penalty = it }
            )

            Spacer(Modifier.height(20.dp))
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AccentSoft)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.invite_code), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AccentInk)
                        Text(
                            code,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            color = Ink
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.White)
                            .clickable {
                                clipboard.setText(AnnotatedString("https://lop.app/r/$code"))
                                copied = true
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(if (copied) stringResource(R.string.copied) else stringResource(R.string.copy_link), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error!!, color = Accent, fontSize = 12.sp)
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val at = parseMillis(dateText, timeText)
                    if (title.isBlank()) {
                        error = "약속 이름을 입력해 주세요."
                        return@Button
                    }
                    if (at == null) {
                        error = "날짜는 2026-12-05, 시간은 19:30 형식으로 입력해 주세요."
                        return@Button
                    }
                    if (customPlace.isBlank() && pickedLat == null) {
                        error = if (java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)) "장소 이름이나 지도 위치를 입력해 주세요." else "Please enter a place name or pick on map."
                        return@Button
                    }
                    if (penalty.what == PenaltyWhat.CUSTOM && penalty.customTitle.isBlank()) {
                        error = "직접 입력할 벌칙의 제목을 입력해 주세요."
                        return@Button
                    }
                    if (penalty.what == PenaltyWhat.PRESET && penalty.presetTitle.isBlank()) {
                        error = "프리셋 벌칙 제목을 입력해 주세요."
                        return@Button
                    }
                    if (penalty.what == PenaltyWhat.FINE && penalty.finePer10Min <= 0) {
                        error = "10분당 벌금 금액을 입력해 주세요."
                        return@Button
                    }
                    if (penalty.what == PenaltyWhat.TREAT && penalty.treatLabel.isBlank()) {
                        error = "한턱 쏘기 항목 이름을 입력해 주세요."
                        return@Button
                    }
                    val isKo = java.util.Locale.getDefault().language.equals("ko", ignoreCase = true)
                    val defaultCustom = if (isKo) "직접 입력한 장소" else "Custom Place"
                    val place = when {
                        pickedLat != null && pickedLng != null ->
                            Place(customPlace.ifBlank { defaultPickedLocation }, "지도에서 선택한 위치", pickedLat, pickedLng)
                        else -> Place(customPlace.trim(), defaultCustom, null, null)
                    }
                    onCreate(
                        CreateRoomInput(
                            title = title.trim(),
                            atMillis = at,
                            place = place,
                            penalty = penalty.syncedTreatHow(),
                            graceMinutes = 0,
                            friends = friends.toList(),
                            code = code
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) {
                Text(stringResource(R.string.create_room_action), fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.create_room_notice_1),
                fontSize = 10.5.sp,
                color = Muted,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.create_room_notice_2),
                fontSize = 10.5.sp,
                color = Muted,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("LOP v0.0.06 (0006)", fontSize = 10.sp, color = Muted)
        }
    }
}

private fun parseMillis(date: String, time: String): Long? = runCatching {
    val datePart = LocalDate.parse(date.trim())
    val timePart = LocalTime.parse(time.trim())
    LocalDateTime.of(datePart, timePart).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}.getOrNull()

private fun generateInviteCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
}
