package com.lop.app.data

import com.lop.app.data.model.Participant
import com.lop.app.data.model.Room

enum class MemberStatus { ARRIVED, MOVING, MISSING }

data class MemberUi(
    val member: Participant,
    val status: MemberStatus,
    /** 실제(또는 데모상) 도착 시각 */
    val arrivedAtMillis: Long? = null,
    /** 약속 시각 기준 지각(분). 음수면 일찍. */
    val lateMinutes: Int = 0,
    /** 목적지까지 남은 거리(m) */
    val distanceMeters: Int? = null
)

/**
 * 위치는 저장하지 않고, "도착 인증" 시각과 그때의 거리만 남깁니다.
 * 데모 방(demoSimulation = true)에서는 친구의 이동 상태를 예정 도착 시각으로 계산합니다.
 */
object RoomLogic {

    fun memberUi(room: Room, member: Participant, nowMillis: Long): MemberUi {
        if (member.isMe) {
            val arrived = member.arrivedAtMillis
            if (arrived != null) {
                return MemberUi(
                    member = member,
                    status = MemberStatus.ARRIVED,
                    arrivedAtMillis = arrived,
                    lateMinutes = minutesBetween(room.atMillis, arrived),
                    distanceMeters = member.lastDistanceMeters
                )
            }
            return if (nowMillis >= room.atMillis) {
                MemberUi(member, MemberStatus.MISSING, null, minutesBetween(room.atMillis, nowMillis), member.lastDistanceMeters)
            } else {
                MemberUi(member, MemberStatus.MOVING, null, 0, member.lastDistanceMeters)
            }
        }

        if (!room.demoSimulation) {
            val arrived = member.arrivedAtMillis
            if (arrived != null) {
                return MemberUi(
                    member = member,
                    status = MemberStatus.ARRIVED,
                    arrivedAtMillis = arrived,
                    lateMinutes = minutesBetween(room.atMillis, arrived),
                    distanceMeters = member.lastDistanceMeters
                )
            }
            return if (nowMillis >= room.atMillis) {
                MemberUi(member, MemberStatus.MISSING, null, minutesBetween(room.atMillis, nowMillis), member.lastDistanceMeters)
            } else {
                MemberUi(member, MemberStatus.MOVING, null, 0, member.lastDistanceMeters)
            }
        }

        val planned = room.atMillis + member.plannedOffsetMin * 60_000L
        return if (nowMillis >= planned) {
            MemberUi(
                member = member,
                status = MemberStatus.ARRIVED,
                arrivedAtMillis = planned,
                lateMinutes = minutesBetween(room.atMillis, planned),
                distanceMeters = 0
            )
        } else {
            MemberUi(member, MemberStatus.MOVING, null, 0, demoDistance(room, member, nowMillis))
        }
    }

    fun memberUis(room: Room, nowMillis: Long): List<MemberUi> =
        room.members.map { memberUi(room, it, nowMillis) }
            .sortedWith(
                compareBy(
                    { it.status.ordinal },
                    { if (it.member.isMe) 0 else 1 }
                )
            )

    fun arrivedCount(room: Room, nowMillis: Long): Int =
        room.members.count { memberUi(room, it, nowMillis).status == MemberStatus.ARRIVED }

    fun remainingMillis(room: Room, nowMillis: Long): Long = room.atMillis - nowMillis

    private fun demoDistance(room: Room, member: Participant, nowMillis: Long): Int {
        val planned = room.atMillis + member.plannedOffsetMin * 60_000L
        val start = if (room.createdAtMillis > 0) room.createdAtMillis else planned - 30 * 60_000L
        val span = (planned - start).coerceAtLeast(10 * 60_000L)
        val ratio = ((planned - nowMillis).toDouble() / span).coerceIn(0.0, 1.0)
        return (member.baseDistanceMeters * ratio).toInt().coerceAtLeast(40)
    }

    private fun minutesBetween(from: Long, to: Long): Int = ((to - from) / 60_000L).toInt()
}
