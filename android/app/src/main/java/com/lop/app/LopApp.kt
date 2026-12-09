package com.lop.app

import android.app.Application
import android.util.Log
import com.kakao.sdk.common.KakaoSdk
import com.lop.app.ads.AdMobHelper
import com.naver.maps.map.NaverMapSdk

class LopApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AdMobHelper.initialize(this)

        // 국내 지도: 네이버 클라우드 플랫폼 Client ID 가 있으면 네이버 지도 SDK 를 초기화합니다.
        val naverClientId = BuildConfig.NAVER_MAP_CLIENT_ID
        Log.d("NaverMapSDK", "LopApp onCreate - Package: '$packageName', Naver Client ID: '$naverClientId'")

        if (naverClientId.isNotBlank()) {
            runCatching {
                val sdk = NaverMapSdk.getInstance(this)
                sdk.client = NaverMapSdk.NcpKeyClient(naverClientId)
                sdk.setOnAuthFailedListener { ex ->
                    Log.e("NaverMapSDK", "Naver Map Auth Failed (401): ${ex.message} [Code: ${ex.errorCode}]", ex)
                }
            }.onFailure { ex ->
                Log.e("NaverMapSDK", "Failed to set NaverMapSdk client", ex)
            }
        }

        // 카카오 디벨로퍼스 네이티브 앱 키가 있으면 카카오 SDK 를 초기화합니다.
        val kakaoKey = BuildConfig.KAKAO_NATIVE_APP_KEY
        if (kakaoKey.isNotBlank()) {
            runCatching { KakaoSdk.init(this, kakaoKey) }
        }
    }
}
