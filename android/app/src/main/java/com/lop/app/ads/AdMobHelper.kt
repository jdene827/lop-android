package com.lop.app.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.lop.app.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * 광고 지면 관리.
 *
 * 지금은 구글 공식 테스트 광고 단위를 씁니다. 실제 수익화 전에
 * res/values/strings.xml 의 admob_* 값을 본인 광고 단위 ID 로 바꾸면 됩니다.
 *
 * 노출 위치(기획)
 *  - 배너    : 약속방 화면 상단 (체류 시간이 긴 화면)
 *  - 전면    : 정산 결과가 공개되는 순간 1회
 */
object AdMobHelper {

    private const val TAG = "AdMobHelper"
    private var interstitial: InterstitialAd? = null
    private var isShowing: Boolean = false
    private val loadToken = AtomicInteger(0)

    fun initialize(context: Context) {
        MobileAds.initialize(context) {
            Log.d(TAG, "MobileAds 초기화 완료")
        }
        loadInterstitial(context)
    }

    fun loadInterstitial(context: Context) {
        val appContext = context.applicationContext ?: context
        val requestToken = loadToken.incrementAndGet()
        val adRequest = AdRequest.Builder().build()
        val unitId = appContext.getString(R.string.admob_interstitial_unit_id)
        InterstitialAd.load(
            appContext,
            unitId,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    if (requestToken != loadToken.get()) {
                        Log.d(TAG, "최신 요청이 아니므로 전면광고 로드 결과를 무시합니다.")
                        return
                    }
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (requestToken != loadToken.get()) {
                        Log.d(TAG, "최신 요청이 아니므로 전면광고 로드 실패 응답을 무시합니다.")
                        return
                    }
                    interstitial = null
                    Log.w(TAG, "전면광고 로드 실패: ${error.message}")
                }
            }
        )
    }

    /** 정산 결과 화면 진입 시 1회 노출. 광고가 없으면 조용히 넘어갑니다. */
    fun showInterstitial(context: Context) {
        if (isShowing) {
            Log.d(TAG, "전면광고가 이미 표시 중이므로 중복 노출을 건너뜁니다.")
            return
        }
        val ad = interstitial ?: run {
            loadInterstitial(context)
            return
        }
        val activity = findActivity(context) ?: run {
            Log.w(TAG, "Activity를 찾을 수 없어 전면광고를 유지하고 노출을 건너뜁니다.")
            return
        }

        val appContext = context.applicationContext ?: context
        isShowing = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                isShowing = true
            }

            override fun onAdDismissedFullScreenContent() {
                isShowing = false
                interstitial = null
                loadInterstitial(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isShowing = false
                interstitial = null
                Log.w(TAG, "전면광고 표시 실패: ${error.message}")
                loadInterstitial(appContext)
            }
        }
        try {
            ad.show(activity)
        } catch (e: Exception) {
            isShowing = false
            interstitial = null
            Log.e(TAG, "전면광고 표시 중 예외 발생: ${e.message}", e)
            loadInterstitial(appContext)
        }
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            val next = current.baseContext
            if (next == null || next === current) return null
            current = next
        }
        return current as? Activity
    }
}
