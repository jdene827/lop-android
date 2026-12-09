package com.lop.app.map

import android.content.res.Configuration
import com.lop.app.BuildConfig
import java.util.Locale

/**
 * 지도 제공자 선택.
 *
 * 이 앱은 **하나의 앱**에서 국내/해외 지도를 자동으로 나눠 씁니다.
 * - 언어 환경이 비한국어(영어 등) → 무조건 Google Maps SDK
 * - 한국어 + 국내(한국 좌표 또는 한국 기기) → 네이버 지도 SDK (국내 지도·주소 품질)
 * - 한국어지만 해외 좌표 → Google Maps SDK
 *
 * 두 SDK 모두 API 키가 필요합니다. 키가 비어 있으면 다른 제공자로 자동 폴백하고,
 * 둘 다 없으면 지도 카드에 안내 문구만 표시합니다(앱은 그대로 동작).
 */
enum class MapProviderType { NAVER, GOOGLE }

/** 지도에 쓰는 좌표(간단한 값 타입). */
data class MapLatLng(val lat: Double, val lng: Double)

/** 지도에 꽂을 핀. 목적지 / 친구 / 나를 구분합니다. */
data class MapPin(
    val lat: Double,
    val lng: Double,
    val label: String,
    val destination: Boolean = false,
    val me: Boolean = false
)

object MapProviders {

    /** 대한민국 대략 경계(제주·울릉도 포함). */
    private const val LAT_MIN = 32.9
    private const val LAT_MAX = 38.7
    private const val LNG_MIN = 124.4
    private const val LNG_MAX = 132.1

    fun isKorea(lat: Double, lng: Double): Boolean =
        lat in LAT_MIN..LAT_MAX && lng in LNG_MIN..LNG_MAX

    /** 좌표와 기기 국가로 기본 제공자를 고릅니다 (한국은 네이버, 그외 해외는 구글 지도). */
    fun preferred(center: MapLatLng?, locale: Locale): MapProviderType {
        if (!locale.language.equals("ko", ignoreCase = true)) return MapProviderType.GOOGLE
        if (center != null) {
            return if (isKorea(center.lat, center.lng)) MapProviderType.NAVER else MapProviderType.GOOGLE
        }
        return if (locale.country.equals("KR", ignoreCase = true)) MapProviderType.NAVER else MapProviderType.GOOGLE
    }

    fun isConfigured(type: MapProviderType): Boolean = when (type) {
        MapProviderType.NAVER -> BuildConfig.NAVER_MAP_CLIENT_ID.isNotBlank()
        MapProviderType.GOOGLE -> BuildConfig.GOOGLE_MAPS_API_KEY.isNotBlank()
    }

    /**
     * 실제로 그릴 지도 제공자를 결정합니다.
     * 한국 지역/환경에서는 네이버 지도를 우선 사용합니다.
     */
    fun resolve(center: MapLatLng?, locale: Locale): MapProviderType? {
        val first = preferred(center, locale)
        if (isConfigured(first)) return first
        val second = if (first == MapProviderType.NAVER) MapProviderType.GOOGLE else MapProviderType.NAVER
        if (isConfigured(second)) return second
        if (isConfigured(MapProviderType.NAVER)) return MapProviderType.NAVER
        if (isConfigured(MapProviderType.GOOGLE)) return MapProviderType.GOOGLE
        return null
    }

    fun localeOf(configuration: Configuration): Locale =
        if (configuration.locales.size() > 0) configuration.locales[0] else Locale.getDefault()
}
