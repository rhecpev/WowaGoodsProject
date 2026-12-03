plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.example.wowagoodsproject"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true  // 추가
    }
    defaultConfig {
        applicationId = "com.example.wowagoodsproject"
        minSdk = 24
        targetSdk = 36
        // 업데이트 테스트용 APK 는 명령줄로 버전을 올려 만든다: -PappVersionCode=19 -PappVersionName=3.0.1
        versionCode = (project.findProperty("appVersionCode") as String?)?.toInt() ?: 20
        versionName = (project.findProperty("appVersionName") as String?) ?: "3.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 배포 경로별 빌드(flavor).
    //  - github: 깃허브 릴리즈 APK. 지금까지 깔린 앱과 같은 패키지 이름이라 그대로 덮어 업데이트된다. 앱 자체 업데이트를 쓴다.
    //  - play: 구글 플레이(AAB). 플레이는 com.example 로 시작하는 이름을 받지 않아 패키지 이름이 다르다(한 번 올리면 못 바꿈).
    //          업데이트는 플레이가 맡으므로 자체 업데이트·APK 설치 권한·정각 알람 권한이 없다(src/play/AndroidManifest.xml).
    //  코드 패키지(namespace)는 둘 다 com.example.wowagoodsproject 그대로다.
    //  테스트: :app:testGithubDebugUnitTest / :app:testPlayDebugUnitTest. 플레이 업로드: :app:bundlePlayRelease
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            buildConfigField("boolean", "SELF_UPDATE", "true")
        }
        create("play") {
            dimension = "distribution"
            applicationId = "com.wuwagoods.app"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    buildTypes {
        release {
            // R8: 안 쓰는 라이브러리 코드(아이콘 묶음 등)를 지우고 다듬는다. 앱 코드는 keep-rules.pro 로 이름까지 그대로 둔다.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "keep-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // 단위 테스트(Robolectric)가 PC 에서 Room DB·리소스를 그대로 쓰게 한다.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // 테스트는 화면 문구를 한국어로 본다(기존 테스트가 한국어 문구를 확인한다). AppLocale 이 이 값을 따른다.
            all { it.systemProperty("wuwa.test.lang", "ko") }
        }
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// 베이스라인 프로필은 play 빌드로 만들지만(baselineprofile 모듈), 코드는 두 빌드가 같으므로 결과를 main 에 넣어
// github 빌드(깃허브 APK)에도 들어가게 한다(src/main/generated/baselineProfiles).
baselineProfile {
    mergeIntoMain = true
}

dependencies {
    // 베이스라인 프로필: 설치할 때(또는 첫 실행 뒤) 자주 쓰는 코드를 미리 컴파일해 둔다. 프로필은 :baselineprofile 이 만든다.
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(project(":baselineprofile"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    // 기기 없이 PC 에서 Room·zip 백업·동기화를 실제로 돌려 보는 테스트용
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test:core:1.6.1")
    // 화면을 PC 에서 눌러 보는 테스트(Robolectric + Compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    // 캐릭터 사진에서 대표색을 뽑는다(마이페이지 캐릭터 비율 게이지)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.gson)
    implementation("io.coil-kt:coil-gif:2.6.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")

}
