package com.lop.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore 연동 구현.
 *
 * 구조
 *  - rooms/{roomId} : 약속방 문서 (members 배열 포함)
 *  - rooms/{roomId}/messages : (확장) 실시간 채팅
 *
 * 준비물
 *  1) Firebase 콘솔에서 Android 앱 등록 (패키지 com.lop.app)
 *  2) app/google-services.json 추가  (샘플: google-services.json.example)
 *  3) app/build.gradle.kts 의 buildConfigField USE_FIREBASE = true
 *  4) FirebaseAuth > Sign-in method > 익명 로그인 사용 설정
 *  5) firestore.rules 배포 (저장소 루트의 firestore.rules 참고)
 *
 * 위치: 24시간 추적은 하지 않습니다. 앱을 열었거나 [📍 내 위치 공유/갱신] 을 누른 순간의
 * 마지막 좌표만 친구들에게 보여 주기 위해 저장합니다(ACCESS_BACKGROUND_LOCATION 미사용).
 */
class FirebaseRepository : RoomRepository {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val rooms = db.collection(COLLECTION)

    override fun observeRooms(): Flow<List<Room>> = callbackFlow {
        val registration = rooms
            .orderBy("atMillis", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Room::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun createRoom(room: Room) {
        ensureSignedIn()
        val document = if (room.id.isBlank()) rooms.document() else rooms.document(room.id)
        document.set(room.copy(id = document.id)).await()
    }

    override suspend fun checkIn(roomId: String, memberId: String, atMillis: Long, distanceMeters: Int?) {
        val ref = rooms.document(roomId)
        val room = ref.get().await().toObject(Room::class.java) ?: return
        val members = room.members.map { member ->
            if (member.id == memberId) member.copy(arrivedAtMillis = atMillis, lastDistanceMeters = distanceMeters)
            else member
        }
        ref.set(room.copy(members = members)).await()
    }

    override suspend fun settle(roomId: String, settledAtMillis: Long) {
        val ref = rooms.document(roomId)
        val room = ref.get().await().toObject(Room::class.java) ?: return
        if (room.settled) return
        val members = room.members.map { member ->
            if (member.isMe || member.arrivedAtMillis != null) member
            else {
                val planned = room.atMillis + member.plannedOffsetMin * 60_000L
                if (settledAtMillis >= planned) member.copy(arrivedAtMillis = planned) else member
            }
        }
        ref.set(
            room.copy(
                settled = true,
                settledAtMillis = settledAtMillis,
                status = RoomStatus.SETTLED,
                members = members
            )
        ).await()
    }

    override suspend fun setDraw(roomId: String, draw: PenaltyDraw) {
        rooms.document(roomId).update("draw", draw).await()
    }

    override suspend fun findByCode(code: String): Room? {
        val snapshot = rooms.whereEqualTo("code", code.trim().uppercase()).limit(1).get().await()
        return snapshot.documents.firstOrNull()?.toObject(Room::class.java)
            ?.copy(id = snapshot.documents.first().id)
    }

    override suspend fun agreePenalty(roomId: String, memberId: String, agreedAtMillis: Long) {
        val ref = rooms.document(roomId)
        val room = ref.get().await().toObject(Room::class.java) ?: return
        if (room.settled) return
        val members = room.members.map { member ->
            if (member.id == memberId) member.copy(agreedAtMillis = agreedAtMillis) else member
        }
        // 전원 OK 면 방을 ACTIVE 로 전환합니다. (합의 대기 중일 때만)
        val status = if (room.status == RoomStatus.PENDING_AGREEMENT && members.isNotEmpty() && members.all { it.hasAgreed }) {
            RoomStatus.ACTIVE
        } else room.status
        ref.set(room.copy(members = members, status = status)).await()
    }

    override suspend fun shareLocation(
        roomId: String,
        memberId: String,
        lat: Double,
        lng: Double,
        atMillis: Long,
        distanceMeters: Int?
    ) {
        val ref = rooms.document(roomId)
        val room = ref.get().await().toObject(Room::class.java) ?: return
        val members = room.members.map { member ->
            if (member.id == memberId) member.copy(
                lastLat = lat,
                lastLng = lng,
                lastLocationUpdatedAtMillis = atMillis,
                lastDistanceMeters = distanceMeters
            ) else member
        }
        ref.set(room.copy(members = members)).await()
    }

    override suspend fun updatePenalty(roomId: String, penalty: Penalty, atMillis: Long) {
        val ref = rooms.document(roomId)
        val room = ref.get().await().toObject(Room::class.java) ?: return
        if (room.settled) return
        // 벌칙을 수정하면 기존 OK 를 모두 초기화하고 다시 전원 동의를 받습니다.
        val members = room.members.map { it.copy(agreedAtMillis = null) }
        ref.set(
            room.copy(
                penalty = penalty,
                penaltyUpdatedAtMillis = atMillis,
                members = members,
                status = RoomStatus.PENDING_AGREEMENT
            )
        ).await()
    }

    override suspend fun updatePenaltyLive(roomId: String, penalty: Penalty) {
        // 정산 화면 조정 — penalty 필드만 갱신하고 OK/상태는 건드리지 않습니다.
        rooms.document(roomId).update("penalty", penalty).await()
    }

    override suspend fun renameMe(nickname: String) {
        // 내가 참여한 방의 닉네임만 갱신합니다.
        val uid = ensureSignedIn()
        val snapshot = rooms.whereEqualTo("memberIds", uid).get().await()
        snapshot.documents.forEach { doc ->
            val room = doc.toObject(Room::class.java) ?: return@forEach
            val members = room.members.map { if (it.id == uid) it.copy(nickname = nickname) else it }
            rooms.document(doc.id).update("members", members).await()
        }
    }

    private suspend fun ensureSignedIn(): String {
        val current = auth.currentUser
        if (current != null) return current.uid
        return auth.signInAnonymously().await().user?.uid.orEmpty()
    }

    companion object {
        private const val COLLECTION = "rooms"
    }
}
