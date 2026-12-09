package com.lop.app.ads

import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.lop.app.R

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

    fun initialize(context: Context) {
        MobileAds.initialize(context) {
            Log.d(TAG, "MobileAds initialized")
        }
        loadInterstitial(context)
    }

    fun loadInterstitial(context: Context) {
        val adRequest = AdRequest.Builder().build()
        val unitId = context.getString(R.string.admob_interstitial_unit_id)
        InterstitialAd.load(
            context,
            unitId,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    Log.w(TAG, "interstitial load failed: ${error.message}")
                }
            }
        )
    }

    /** 정산 결과 화면 진입 시 1회 노출. 광고가 없으면 조용히 넘어갑니다. */
    fun showInterstitial(context: Context) {
        val ad = interstitial ?: run {
            loadInterstitial(context)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial(context)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                loadInterstitial(context)
            }
        }
        ad.show(
            context as? android.app.Activity
                ?: return
        )
    }
}
