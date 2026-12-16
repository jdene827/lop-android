package com.lop.app.data

import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.Room
import kotlinx.coroutines.flow.Flow

/**
 * 저장소 경계. 지금은 DemoRoomRepository(기기 안 메모리)로 동작하고,
 * Firebase 프로젝트를 연결하면 FirebaseRepository 로 바꿔 끼웁니다.
 */
interface RoomRepository {
    /** 현재 사용자 id (데모 "me", Firebase 익명 uid) */
    suspend fun myId(): String

    suspend fun createRoom(room: Room)

    /** 초대 코드로 입장합니다. 없으면 null. */
    suspend fun joinByCode(code: String, nickname: String): Room?

    suspend fun renameMe(nickname: String)

    /** 룰렛·주사위·사다리타기 결과를 저장합니다. */
    suspend fun setDraw(roomId: String, draw: PenaltyDraw)

    suspend fun checkIn(roomId: String, memberId: String, atMillis: Long, distanceMeters: Int?)

    /** [👍 이 벌칙에 OK] — 참여자 한 명이 벌칙에 동의합니다. 전원 동의 시 방이 ACTIVE 로 전환됩니다. */
    suspend fun agreePenalty(roomId: String, memberId: String, agreedAtMillis: Long)

    /** [📍 내 위치 공유/갱신] — 앱을 연 동안 누른 순간의 위치만 기록합니다. */
    suspend fun shareLocation(
        roomId: String,
        memberId: String,
        lat: Double,
        lng: Double,
        atMillis: Long,
        distanceMeters: Int?
    )

    /** 방장이 벌칙을 수정합니다. 기존 OK 는 모두 초기화됩니다. */
    suspend fun updatePenalty(roomId: String, penalty: Penalty, atMillis: Long)

    /**
     * 정산 화면에서 고른 방식(how) · 순위별 비율 · 한턱 쏘기 실제 결제 총액만 갱신합니다.
     * 방이 이미 확정된 뒤의 조정이라 기존 OK 는 건드리지 않습니다.
     */
    suspend fun updatePenaltyLive(roomId: String, penalty: Penalty)

    suspend fun settle(roomId: String, settledAtMillis: Long)

    fun observeRooms(): Flow<List<Room>>
}
