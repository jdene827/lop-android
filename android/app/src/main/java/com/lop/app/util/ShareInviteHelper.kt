package com.lop.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.kakao.sdk.share.ShareClient
import com.kakao.sdk.template.model.Button
import com.kakao.sdk.template.model.Content
import com.kakao.sdk.template.model.FeedTemplate
import com.kakao.sdk.template.model.Link
import com.lop.app.BuildConfig
import com.lop.app.data.model.Room

/**
 * 초대장 공유.
 *
 * 기본 동작: **Android 시스템 공유 시트(Intent.ACTION_SEND)**
 *  - 카카오톡, 인스타그램 DM, 문자, WhatsApp, 디스코드 등 사용자가 원하는 앱을 고릅니다.
 *  - 별도 앱 키가 필요 없고, 영문/글로벌 버전에서도 그대로 동작합니다.
 *
 * 선택 동작: 카카오 디벨로퍼스 네이티브 앱 키가 설정돼 있으면
 *  [shareViaKakaoSdk] 로 카카오톡 초대 카드(FeedTemplate)를 보낼 수도 있습니다.
 *  (키가 없거나 카카오톡 미설치면 자동으로 시스템 공유로 폴백)
 */
object ShareInviteHelper {

    /** 카톡방·DM·문자에 붙여넣을 초대장 문구 (약속·벌칙 요약 + 초대 링크). */
    fun inviteMessage(room: Room): String = buildString {
        appendLine("🎯 ${room.title} — 선착순(LOP) 약속")
        appendLine("📅 ${Formats.dateTime(room.atMillis)} · ${room.place.name}")
        appendLine("⚖️ 벌칙: ${room.penalty.summary()}")
        appendLine("🎯 대상: ${room.penalty.planLine(room.members.size)}" +
            if (room.penalty.what == com.lop.app.data.model.PenaltyWhat.FINE) " · 유예 ${room.graceMinutes}분" else "")
        appendLine("✅ 친구 전원이 OK 하면 시작! 링크로 들어와서 [👍 이 벌칙에 OK] 눌러 줘.")
        append("👉 ${room.inviteLink()}  (초대 코드 ${room.code})")
    }

    /** 초대장 제목(공유 시트 제목). */
    fun inviteSubject(room: Room): String = "${room.title} · 선착순(LOP) 초대장"

    /**
     * 메인 공유: Android 시스템 공유 시트.
     * 사용자가 카카오톡·인스타 DM·SMS·디스코드 등 원하는 앱을 직접 고릅니다.
     */
    fun shareInvite(context: Context, room: Room) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, inviteSubject(room))
            putExtra(Intent.EXTRA_TEXT, inviteMessage(room))
        }
        val chooser = Intent.createChooser(send, "초대장 공유하기").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (t: Throwable) {
            Toast.makeText(context, "공유할 앱을 찾지 못했어요. 초대 코드를 직접 보내 주세요.", Toast.LENGTH_SHORT).show()
        }
    }

    /** 초대 링크만 텍스트로 복사할 때 쓰는 값. */
    fun inviteUri(room: Room): Uri = Uri.parse(room.inviteLink())

    /** 카카오 디벨로퍼스 네이티브 앱 키가 채워져 있는지(선택 기능). */
    fun isKakaoConfigured(): Boolean = BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()

    /**
     * 선택 기능: 카카오 SDK v2 ShareClient 로 카카오톡 초대 카드 보내기.
     * @return true 면 카카오 SDK 공유를 시작함, false 면 호출한 쪽에서 [shareInvite] 로 폴백하세요.
     */
    fun shareViaKakaoSdk(context: Context, room: Room): Boolean {
        if (!isKakaoConfigured()) return false

        val link = Link(
            webUrl = room.inviteLink(),
            mobileWebUrl = room.inviteLink(),
            androidExecutionParams = mapOf("code" to room.code)
        )
        val feed = FeedTemplate(
            content = Content(
                title = "🎯 ${room.title}",
                description = "${Formats.dateTime(room.atMillis)} · ${room.place.name}\n벌칙: ${room.penalty.summary()}\n대상: ${room.penalty.planLine(room.members.size)}",
                imageUrl = BRAND_IMAGE_URL,
                link = link
            ),
            buttons = listOf(Button("약속방 들어가기", link))
        )

        return try {
            ShareClient.instance.shareDefault(context, feed) { _, error ->
                if (error != null) shareInvite(context, room)
            }
            true
        } catch (t: Throwable) {
            false
        }
    }

    /** 카카오 SDK 가 기본으로 쓰는 카드 이미지(없으면 카카오 기본 이미지로 대체됩니다). */
    private const val BRAND_IMAGE_URL = "https://lop.app/og-invite.png"
}
