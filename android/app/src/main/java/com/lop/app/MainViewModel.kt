package com.lop.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lop.app.data.DemoRoomRepository
import com.lop.app.data.FirebaseRepository
import com.lop.app.data.RoomRepository
import com.lop.app.data.model.Participant
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.Place
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** 약속 만들기 화면에서 넘어오는 입력값. */
data class CreateRoomInput(
    val title: String,
    val atMillis: Long,
    val place: Place,
    val penalty: Penalty,
    val graceMinutes: Int,
    val friends: List<String>,
    val code: String
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository: RoomRepository =
        if (BuildConfig.USE_FIREBASE) FirebaseRepository() else DemoRoomRepository()

    val rooms: StateFlow<List<Room>> = repository.observeRooms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _nickname = MutableStateFlow("나")
    val nickname: StateFlow<String> = _nickname.asStateFlow()

    /** 데모용 시간 이동(분). 실제 서비스에서는 0으로 두고 쓰지 않습니다. */
    private val _clockOffsetMillis = MutableStateFlow(0L)
    val clockOffsetMillis: StateFlow<Long> = _clockOffsetMillis.asStateFlow()

    val isDemo: Boolean get() = !BuildConfig.USE_FIREBASE

    fun now(): Long = System.currentTimeMillis() + _clockOffsetMillis.value

    fun createRoom(input: CreateRoomInput, onCreated: (Room) -> Unit) {
        viewModelScope.launch {
            val myId = repository.myId()
            val members = buildList {
                add(Participant(id = myId, nickname = _nickname.value, isMe = true, baseDistanceMeters = 1800))
                if (isDemo) {
                    input.friends.forEachIndexed { index, name ->
                        val offsets = listOf(-6, 4, 9, 12)
                        add(
                            Participant(
                                id = "guest_$index",
                                nickname = name,
                                plannedOffsetMin = offsets[index % offsets.size],
                                baseDistanceMeters = 1200 + index * 1100
                            )
                        )
                    }
                }
            }
            val room = Room(
                id = UUID.randomUUID().toString(),
                code = input.code,
                title = input.title.trim(),
                atMillis = input.atMillis,
                createdAtMillis = System.currentTimeMillis(),
                place = input.place,
                penalty = input.penalty,
                graceMinutes = input.graceMinutes,
                members = members,
                // 약속을 만들면 바로 진행되지 않고, 벌칙 합의 대기(PENDING_AGREEMENT)로 열립니다.
                status = RoomStatus.PENDING_AGREEMENT,
                penaltyUpdatedAtMillis = System.currentTimeMillis(),
                demoSimulation = isDemo
            )
            repository.createRoom(room)
            onCreated(room)
        }
    }

    fun joinByCode(code: String, onResult: (Room?) -> Unit) {
        if (code.isBlank()) {
            onResult(null)
            return
        }
        viewModelScope.launch { onResult(repository.joinByCode(code, _nickname.value)) }
    }

    fun checkIn(roomId: String, distanceMeters: Int?) {
        viewModelScope.launch { repository.checkIn(roomId, repository.myId(), now(), distanceMeters) }
    }

    fun settle(roomId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.settle(roomId, now())
            onDone()
        }
    }

    /** 정산 화면에서 계산한 룰렛·주사위·사다리타기 결과를 저장합니다. */
    fun applyDraw(roomId: String, draw: PenaltyDraw) {
        if (draw.winnerId.isBlank()) return
        viewModelScope.launch { repository.setDraw(roomId, draw) }
    }

    /** [👍 이 벌칙에 OK] — 내가 벌칙에 동의합니다. */
    fun agree(roomId: String, memberId: String? = null) {
        viewModelScope.launch {
            val id = memberId ?: repository.myId()
            repository.agreePenalty(roomId, id, now())
        }
    }

    /** 데모 도구: 아직 OK 하지 않은 친구들을 한 번에 OK 처리합니다. */
    fun simulateFriendsAgree(room: Room) {
        if (!isDemo) return
        val waiting = room.members.filter { !it.isMe && !it.hasAgreed }
        if (waiting.isEmpty()) return
        viewModelScope.launch {
            waiting.forEach { repository.agreePenalty(room.id, it.id, now()) }
        }
    }

    /** [📍 내 위치 공유/갱신] — 지금 위치를 마지막 위치로 기록합니다. */
    fun shareMyLocation(roomId: String, lat: Double, lng: Double) {
        val place = rooms.value.firstOrNull { it.id == roomId }?.place
        val distance = if (place?.lat != null && place.lng != null) {
            com.lop.app.util.GeoUtils.distanceMeters(place.lat, place.lng, lat, lng)
        } else null
        viewModelScope.launch { repository.shareLocation(roomId, repository.myId(), lat, lng, now(), distance) }
    }

    /** 방장이 벌칙을 수정합니다. 기존 OK 는 모두 초기화됩니다. */
    fun updatePenalty(roomId: String, penalty: Penalty) {
        viewModelScope.launch { repository.updatePenalty(roomId, penalty, now()) }
    }

    /** 정산 화면에서 방식·순위별 비율·한턱 쏘기 총액을 바꿉니다. (OK 초기화 없음) */
    fun updatePenaltyLive(roomId: String, penalty: Penalty) {
        viewModelScope.launch { repository.updatePenaltyLive(roomId, penalty) }
    }

    fun renameMe(nickname: String) {
        val trimmed = nickname.trim().take(10)
        if (trimmed.isEmpty()) return
        _nickname.value = trimmed
        viewModelScope.launch { repository.renameMe(trimmed) }
    }

    /** 데모 도구: 시간을 앞으로 돌려 정산 화면을 바로 확인합니다. */
    fun advanceDemoTime(minutes: Int) {
        _clockOffsetMillis.value += minutes * 60_000L
    }

    companion object {
        const val ME_ID = "me"
    }
}
