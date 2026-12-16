package com.lop.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.lop.app.data.model.Participant
import com.lop.app.data.model.Penalty
import com.lop.app.data.model.PenaltyDraw
import com.lop.app.data.model.Room
import com.lop.app.data.model.RoomStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Firestore 연동 구현.
 *
 * 구조
 *  - rooms/{roomId} : 약속방 문서 (members 배열 · memberIds 배열 · ownerUid 포함)
 *  - inviteCodes/{CODE} : 초대 코드 → roomId 조회표
 *  - users/{uid} : 내가 참여한 roomIds 인덱스 + 내 닉네임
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
    private val rooms = db.collection(ROOMS)

    override suspend fun myId(): String = ensureSignedIn()

    override fun observeRooms(): Flow<List<Room>> = callbackFlow {
        val uid = ensureSignedIn()
        val cached = ConcurrentHashMap<String, Room>()
        val listeners = ConcurrentHashMap<String, ListenerRegistration>()

        // push() 라는 이름으로 둡니다(ProducerScope.emit 과 이름이 겹치지 않게)
        fun push() = trySend(cached.values.sortedByDescending { it.atMillis })

        val userRegistration = db.collection(USERS).document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                val ids = (snapshot?.get("roomIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                ids.filter { !listeners.containsKey(it) }.forEach { roomId ->
                    listeners[roomId] = rooms.document(roomId).addSnapshotListener { doc, err ->
                        if (err != null) return@addSnapshotListener
                        if (doc == null || !doc.exists()) {
                            cached.remove(roomId)
                            push()
                        } else {
                            val room = doc.toObject(Room::class.java)
                            if (room != null) {
                                cached[roomId] = room.copy(id = roomId).withMe(uid).copy(demoSimulation = false)
                            }
                            push()
                        }
                    }
                }
                listeners.keys.filter { it !in ids }.forEach { old ->
                    listeners.remove(old)?.remove()
                    cached.remove(old)
                }
                push()
            }
        awaitClose {
            userRegistration.remove()
            listeners.values.forEach { it.remove() }
            listeners.clear()
            cached.clear()
        }
    }

    override suspend fun createRoom(room: Room) {
        val uid = ensureSignedIn()
        val me = room.members.firstOrNull()?.copy(id = uid, isMe = false) ?: Participant(id = uid, nickname = "나")
        // 실 모드에서는 친구를 미리 만들지 않습니다(초대 링크로 입장). 데모 흉내용 guest 는 넣지 않습니다.
        val members = listOf(me)
        val roomId = room.id.ifBlank { rooms.document().id }

        var code = room.code.trim().uppercase().ifBlank { randomCode() }
        var free = false
        for (attempt in 0 until 5) {
            val exists = db.collection(INVITE_CODES).document(code).get().await().exists()
            if (!exists) { free = true; break }
            code = randomCode()
        }
        if (!free) throw IllegalStateException("초대 코드를 만들 수 없습니다")

        val saved = room.copy(
            id = roomId, code = code, members = members,
            memberIds = listOf(uid), ownerUid = uid, demoSimulation = false
        )
        val batch = db.batch()
        batch.set(rooms.document(roomId), saved.forWrite())
        batch.set(
            db.collection(INVITE_CODES).document(code),
            mapOf("roomId" to roomId, "createdBy" to uid, "createdAtMillis" to System.currentTimeMillis())
        )
        batch.set(
            db.collection(USERS).document(uid),
            mapOf("roomIds" to FieldValue.arrayUnion(roomId), "nickname" to me.nickname),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    override suspend fun joinByCode(code: String, nickname: String): Room? {
        val uid = ensureSignedIn()
        val normalized = code.trim().uppercase()
        if (normalized.isBlank()) return null
        val invite = db.collection(INVITE_CODES).document(normalized).get().await()
        val roomId = invite.getString("roomId") ?: return null
        val ref = rooms.document(roomId)

        // 이미 참가자면 그 방을 그대로 돌려줍니다. (참가자는 단건 읽기 권한이 있습니다)
        val mine = runCatching { ref.get().await().toObject(Room::class.java) }.getOrNull()
        if (mine != null && uid in mine.memberIds) {
            return mine.copy(id = roomId).withMe(uid)
        }

        // 처음 들어올 때: 읽지 않고 arrayUnion 으로 본인만 추가합니다.
        val entry = mapOf(
            "id" to uid, "nickname" to nickname,
            "isMe" to false, "plannedOffsetMin" to 0, "baseDistanceMeters" to 0
        )
        runCatching {
            ref.update(
                "members", FieldValue.arrayUnion(entry),
                "memberIds", FieldValue.arrayUnion(uid)
            ).await()
            db.collection(USERS).document(uid)
                .set(mapOf("roomIds" to FieldValue.arrayUnion(roomId), "nickname" to nickname), SetOptions.merge())
                .await()
        }.getOrElse { return null }

        return ref.get().await().toObject(Room::class.java)?.copy(id = roomId)?.withMe(uid)
    }

    override suspend fun checkIn(roomId: String, memberId: String, atMillis: Long, distanceMeters: Int?) {
        val ref = rooms.document(roomId)
        db.runTransaction<Unit> { transaction ->
            val room = transaction.get(ref).toObject(Room::class.java)
            if (room == null) return@runTransaction
            val members = room.members.map {
                if (it.id == memberId) it.copy(arrivedAtMillis = atMillis, lastDistanceMeters = distanceMeters) else it
            }
            transaction.set(ref, room.copy(members = members).forWrite())
            Unit
        }.await()
    }

    override suspend fun settle(roomId: String, settledAtMillis: Long) {
        val ref = rooms.document(roomId)
        db.runTransaction<Unit> { transaction ->
            val room = transaction.get(ref).toObject(Room::class.java)
            if (room == null || room.settled) return@runTransaction
            transaction.set(
                ref,
                room.copy(
                    settled = true,
                    settledAtMillis = settledAtMillis,
                    status = RoomStatus.SETTLED
                ).forWrite()
            )
            Unit
        }.await()
    }

    override suspend fun setDraw(roomId: String, draw: PenaltyDraw) {
        rooms.document(roomId).update("draw", draw).await()
    }

    override suspend fun agreePenalty(roomId: String, memberId: String, agreedAtMillis: Long) {
        val ref = rooms.document(roomId)
        db.runTransaction<Unit> { transaction ->
            val room = transaction.get(ref).toObject(Room::class.java)
            if (room == null || room.settled) return@runTransaction
            val members = room.members.map { member ->
                if (member.id == memberId) member.copy(agreedAtMillis = agreedAtMillis) else member
            }
            // 전원 OK 면 방을 ACTIVE 로 전환합니다. (합의 대기 중일 때만)
            val status = if (room.status == RoomStatus.PENDING_AGREEMENT && members.isNotEmpty() && members.all { it.hasAgreed }) {
                RoomStatus.ACTIVE
            } else room.status
            transaction.set(ref, room.copy(members = members, status = status).forWrite())
            Unit
        }.await()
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
        db.runTransaction<Unit> { transaction ->
            val room = transaction.get(ref).toObject(Room::class.java)
            if (room == null) return@runTransaction
            val members = room.members.map { member ->
                if (member.id == memberId) member.copy(
                    lastLat = lat,
                    lastLng = lng,
                    lastLocationUpdatedAtMillis = atMillis,
                    lastDistanceMeters = distanceMeters
                ) else member
            }
            transaction.set(ref, room.copy(members = members).forWrite())
            Unit
        }.await()
    }

    override suspend fun updatePenalty(roomId: String, penalty: Penalty, atMillis: Long) {
        val ref = rooms.document(roomId)
        db.runTransaction<Unit> { transaction ->
            val room = transaction.get(ref).toObject(Room::class.java)
            if (room == null || room.settled) return@runTransaction
            // 벌칙을 수정하면 기존 OK 를 모두 초기화하고 다시 전원 동의를 받습니다.
            val members = room.members.map { it.copy(agreedAtMillis = null) }
            transaction.set(
                ref,
                room.copy(
                    penalty = penalty,
                    penaltyUpdatedAtMillis = atMillis,
                    members = members,
                    status = RoomStatus.PENDING_AGREEMENT
                ).forWrite()
            )
            Unit
        }.await()
    }

    override suspend fun updatePenaltyLive(roomId: String, penalty: Penalty) {
        // 정산 화면 조정 — penalty 필드만 갱신하고 OK/상태는 건드리지 않습니다.
        rooms.document(roomId).update("penalty", penalty).await()
    }

    override suspend fun renameMe(nickname: String) {
        // 내가 참여한 방의 닉네임만 갱신합니다.
        val uid = ensureSignedIn()
        val userRef = db.collection(USERS).document(uid)
        userRef.set(mapOf("nickname" to nickname), SetOptions.merge()).await()
        val ids = (userRef.get().await().get("roomIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        ids.forEach { roomId ->
            val ref = rooms.document(roomId)
            db.runTransaction<Unit> { transaction ->
                val room = transaction.get(ref).toObject(Room::class.java)
                if (room == null || uid !in room.memberIds) return@runTransaction
                val members = room.members.map { if (it.id == uid) it.copy(nickname = nickname) else it }
                transaction.set(ref, room.copy(members = members).forWrite())
                Unit
            }.await()
        }
    }

    private suspend fun ensureSignedIn(): String {
        val current = auth.currentUser
        if (current != null) return current.uid
        return auth.signInAnonymously().await().user?.uid.orEmpty()
    }

    private fun randomCode(): String =
        (1..6).map { ALPHABET[Random.nextInt(ALPHABET.length)] }.joinToString("")

    companion object {
        private const val ROOMS = "rooms"
        private const val INVITE_CODES = "inviteCodes"
        private const val USERS = "users"
        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    }
}
