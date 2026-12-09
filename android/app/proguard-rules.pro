# ===========================================================================
# LOP (선착순) — 릴리스(minify + shrinkResources) ProGuard/R8 규칙
#   비공개 테스트 .aab 빌드에서 Firebase · AdMob · 네이버 지도 · 카카오 SDK ·
#   Gson / kotlinx.serialization 이 리플렉션으로 쓰는 클래스를 유지합니다.
# ===========================================================================

# --- 앱 모델 (Firestore toObject 역직렬화) --------------------------------
-keep class com.lop.app.data.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes RuntimeVisibleAnnotations
-keepattributes RuntimeVisibleParameterAnnotations
-keepattributes MethodParameters

# enum 이름/값 (Firestore 에 이름으로 저장되는 PenaltyWhat · PenaltyHow · TreatAgree)
-keepclassmembers enum com.lop.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Firebase -------------------------------------------------------------
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# --- AdMob ----------------------------------------------------------------
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.ads.** { public *; }

# --- 네이버 지도 SDK -------------------------------------------------------
-keep class com.naver.maps.** { *; }
-keep interface com.naver.maps.** { *; }
-dontwarn com.naver.maps.**

# --- 카카오 SDK ------------------------------------------------------------
-keep class com.kakao.sdk.** { *; }
-keep class com.kakao.** { *; }
-dontwarn com.kakao.**

# --- Gson (Firebase SDK 내부 사용 · 선택 라이브러리) -----------------------
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# --- kotlinx.serialization (직렬화 모델을 추가할 때를 위한 유지 규칙) -------
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.lop.app.**$$serializer { *; }
-keepclassmembers class com.lop.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.lop.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Compose / 코루틴 경고 정리 -------------------------------------------
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
