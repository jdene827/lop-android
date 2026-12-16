package com.lop.app.data

import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Firebase 설정 없이도 앱을 바로 실행해 볼 수 있게 해 주는 데모 저장소.
 * 앱을 끄면 데이터가 사라질 뿐, 화면 흐름은 실제와 동일하게 동작합니다.
 */
class DemoRoomRepository : RoomRepository {

    private val _rooms = MutableStateFlow<List<Room>>(emptyList())

    override suspend fun myId(): String = "me"

    override fun observeRooms(): Flow<List<Room>> = _rooms.asStateFlow()

    override suspend fun createRoom(room: Room) {
        val saved = room.copy(
            members = room.members.map { if (it.isMe) it.copy(id = "me") else it },
            memberIds = listOf("me"),
            demoSimulation = true
        )
        _rooms.update { listOf(saved) + it }
    }

    override suspend fun checkIn(roomId: String, memberId: String, atMillis: Long, distanceMeters: Int?) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id != roomId) room
                else room.copy(
                    members = room.members.map { member ->
                        if (member.id != memberId) member
                        else member.copy(
                            arrivedAtMillis = atMillis,
                            lastDistanceMeters = distanceMeters,
                            lastLocationUpdatedAtMillis = atMillis
                        )
                    }
                )
            }
        }
    }

    override suspend fun settle(roomId: String, settledAtMillis: Long) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id != roomId || room.settled) room
                else room.copy(
                    settled = true,
                    status = RoomStatus.SETTLED,
                    settledAtMillis = settledAtMillis,
                    members = room.members.map { member ->
                        if (member.isMe || member.arrivedAtMillis != null) member
                        else {
                            val planned = room.atMillis + member.plannedOffsetMin * 60_000L
                            if (settledAtMillis >= planned) member.copy(arrivedAtMillis = planned) else member
                        }
                    }
                )
            }
        }
    }

    override suspend fun setDraw(roomId: String, draw: PenaltyDraw) {
        _rooms.update { rooms -> rooms.map { if (it.id == roomId) it.copy(draw = draw) else it } }
    }

    override suspend fun joinByCode(code: String, nickname: String): Room? =
        _rooms.value.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

    override suspend fun renameMe(nickname: String) {
        _rooms.update { rooms ->
            rooms.map { room ->
                room.copy(members = room.members.map { if (it.isMe) it.copy(nickname = nickname) else it })
            }
        }
    }

    override suspend fun agreePenalty(roomId: String, memberId: String, agreedAtMillis: Long) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id != roomId) room
                else {
                    val updated = room.copy(
                        members = room.members.map { member ->
                            if (member.id == memberId) member.copy(agreedAtMillis = agreedAtMillis) else member
                        }
                    )
                    updated.activateIfAllAgreed()
                }
            }
        }
    }

    override suspend fun shareLocation(
        roomId: String,
        memberId: String,
        lat: Double,
        lng: Double,
        atMillis: Long,
        distanceMeters: Int?
    ) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id != roomId) room
                else {
                    val computed = distanceMeters ?: room.place.let { place ->
                        val pLat = place.lat
                        val pLng = place.lng
                        if (pLat != null && pLng != null) {
                            com.lop.app.util.GeoUtils.distanceMeters(pLat, pLng, lat, lng)
                        } else null
                    }
                    room.copy(
                        members = room.members.map { member ->
                            if (member.id != memberId) member
                            else member.copy(
                                lastLat = lat,
                                lastLng = lng,
                                lastLocationUpdatedAtMillis = atMillis,
                                lastDistanceMeters = computed
                            )
                        }
                    )
                }
            }
        }
    }

    override suspend fun updatePenalty(roomId: String, penalty: Penalty, atMillis: Long) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id != roomId || room.settled) room
                else room.copy(
                    penalty = penalty,
                    penaltyUpdatedAtMillis = atMillis,
                    members = room.members.map { it.copy(agreedAtMillis = null) },
                    status = RoomStatus.PENDING_AGREEMENT
                )
            }
        }
    }

    override suspend fun updatePenaltyLive(roomId: String, penalty: Penalty) {
        _rooms.update { rooms ->
            rooms.map { room ->
                if (room.id == roomId) room.copy(penalty = penalty) else room
            }
        }
    }

    private fun Room.activateIfAllAgreed(): Room {
        if (settled || status != RoomStatus.PENDING_AGREEMENT) return this
        if (members.isEmpty() || !members.all { it.hasAgreed }) return this
        return copy(status = RoomStatus.ACTIVE)
    }
}
