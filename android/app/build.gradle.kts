import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// google-services.json 이 있을 때만 Firebase 플러그인을 적용합니다.
// (파일이 없으면 데모 저장소로 동작하므로, 설정 없이도 바로 빌드·실행됩니다.)
if (file("google-services.json").exists()) {
    plugins.apply("com.google.gms.google-services")
}

// ---------------------------------------------------------------------------
// 키 설정 (없으면 비워 두세요. 비어 있어도 앱은 그대로 실행됩니다.)
//   NAVER_MAP_CLIENT_ID  : 네이버 클라우드 플랫폼 Client ID → 국내 지도
//   GOOGLE_MAPS_API_KEY  : Google Maps SDK for Android 키 → 해외 지도
//   KAKAO_NATIVE_APP_KEY : 카카오 디벨로퍼스 네이티브 앱 키 → 카카오톡 초대 카드
// gradle.properties 또는 local.properties 에 넣으면 됩니다. (README 참고)
// ---------------------------------------------------------------------------
val googleMapsApiKey: String =
    (project.findProperty("GOOGLE_MAPS_API_KEY") as String?)
        ?: (providers.gradleProperty("GOOGLE_MAPS_API_KEY").getOrElse(""))
val kakaoNativeAppKey: String =
    (project.findProperty("KAKAO_NATIVE_APP_KEY") as String?)
        ?: (providers.gradleProperty("KAKAO_NATIVE_APP_KEY").getOrElse(""))
val naverMapClientId: String =
    (project.findProperty("NAVER_MAP_CLIENT_ID") as String?)
        ?: (providers.gradleProperty("NAVER_MAP_CLIENT_ID").getOrElse(""))

// ---------------------------------------------------------------------------
// 릴리스 서명 (비공개 테스트 .aab 제출용)
//   android/keystore.properties 가 있으면 그 값으로 release 에 서명합니다.
//   파일이 없으면 서명 없이 빌드하고 안내만 남깁니다.
//   (형식은 android/keystore.properties.example 참고)
// ---------------------------------------------------------------------------
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties()
if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { keystoreProps.load(it) }
}
val keystoreStoreFile: String? = keystoreProps.getProperty("storeFile")
val hasKeystore = keystorePropsFile.exists() &&
    !keystoreStoreFile.isNullOrBlank() &&
    keystoreProps.getProperty("storePassword") != null &&
    keystoreProps.getProperty("keyAlias") != null &&
    keystoreProps.getProperty("keyPassword") != null

if (!hasKeystore) {
    logger.lifecycle(
        "ℹ️  keystore.properties 가 없어 release 서명을 건너뜁니다. " +
            "구글 플레이 업로드용 .aab 는 android/README.md 의 '비공개 테스트 제출' 절차로 서명하세요."
    )
}

android {
    namespace = "com.lop.app"
    // 구글 플레이 정책: 2026-08-31 부터 신규 앱·업데이트는 Android 16(API 36) 이상 target 필수
    //   → compileSdk/targetSdk 36, API 36 최소 지원 AGP 8.9.1 + Gradle 8.11.1 조합
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lop.app"
        minSdk = 26
        @Suppress("OldTargetApi")
        targetSdk = 36
        // 버전: 0006 / 0.0.06
        versionCode = 6
        versionName = "0.0.06"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        // Firebase 프로젝트를 연결한 뒤 true 로 바꾸면 FirestoreRoomRepository 가 사용됩니다.
        buildConfigField("boolean", "USE_FIREBASE", "false")

        // 카카오 SDK 초기화에 쓰는 네이티브 앱 키 (비어 있으면 시스템 공유로 폴백)
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")

        // 지도: 국내 = 네이버 지도 SDK, 해외 = Google Maps SDK (MapProviders 가 자동 선택)
        buildConfigField("String", "NAVER_MAP_CLIENT_ID", "\"$naverMapClientId\"")
        buildConfigField("String", "GOOGLE_MAPS_API_KEY", "\"$googleMapsApiKey\"")

        manifestPlaceholders["kakaoScheme"] = if (kakaoNativeAppKey.isBlank()) "kakao" else "kakao$kakaoNativeAppKey"
        manifestPlaceholders["naverMapsClientId"] = naverMapClientId.ifBlank { "YOUR_NAVER_CLIENT_ID" }
        manifestPlaceholders["googleMapsApiKey"] = googleMapsApiKey.ifBlank { "YOUR_GOOGLE_MAPS_API_KEY" }
    }

    signingConfigs {
        if (hasKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreStoreFile!!)
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // google-services.json 의 package_name 과 일치해야 하므로 applicationIdSuffix 는 쓰지 않습니다.
            versionNameSuffix = "-debug"
        }
        release {
            // 비공개 테스트(.aab) — 코드·리소스 축소 후 서명
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.kotlinx.coroutines.play.services)

    // 지도: 국내 = 네이버 지도 SDK / 해외 = Google Maps Compose
    implementation(libs.naver.maps)
    implementation(libs.play.services.maps)
    implementation(libs.maps.compose)

    // 카카오톡 초대: Kakao SDK v2 ShareClient (미설정/미설치 시 시스템 공유로 폴백)
    implementation(libs.kakao.share)

    // 위치: 앱을 연 동안의 도착 인증 + 마지막 위치 공유에만 사용합니다.
    implementation(libs.play.services.location)

    // 광고: 테스트 광고 단위로 바로 동작합니다.
    implementation(libs.play.services.ads)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
