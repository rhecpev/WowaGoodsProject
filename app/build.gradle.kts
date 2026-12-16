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
        versionCode = (project.findProperty("appVersionCode") as String?)?.toInt() ?: 25
        versionName = (project.findProperty("appVersionName") as String?) ?: "3.7"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 배포 경로별 빌드(flavor).
    //  - play: 앞으로의 앱(com.wuwagoods.app). 플레이에 AAB 를 올리고, 깃허브 릴리즈에는 플레이 콘솔
    //          'App Bundle 탐색기 → 다운로드 → 서명된 범용 APK'를 올린다. 두 곳이 같은 패키지·같은 서명이라
    //          어느 쪽으로 깔아도 서로 덮어 업데이트되고 데이터가 이어진다. 스스로 받아 설치하지 않는다(플레이 정책):
    //          플레이로 깔았으면 플레이가, 깃허브로 깔았으면 새 버전을 알리고 스토어(공개돼 있으면)나 릴리즈 페이지로 보낸다.
    //          자체 업데이트·APK 설치 권한·정각 알람 권한이 없다(src/play/AndroidManifest.xml).
    //  - github: 옛 깃허브판(com.example.wowagoodsproject)의 마지막 버전용. 새 버전이 나오면 업데이트 대신
    //          '새 앱으로 옮기기'(새 앱 받기 → 데이터 옮기기)를 띄운다(AppUpdater.State.Migrate).
    //          순서: 이 빌드를 깃허브 최신 릴리즈로 먼저 내 옛 사용자가 받게 한 뒤, 그다음 릴리즈부터 play 범용 APK 를 올린다.
    //          (그 전에 play APK 를 최신으로 올리면 옛 버전의 자체 업데이트가 새 앱을 옆에 따로 깔아 데이터가 안 넘어간다)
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
        // 테스트 빌드: 패키지 이름이 달라 깃허브·플레이판 옆에 따로 깔린다(데이터도 따로). 이름은 src/debug/res 에서 [테스트] 를 붙인다.
        debug {
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
        }
        release {
            // R8: 안 쓰는 라이브러리 코드(아이콘 묶음 등)를 지우고 다듬는다. 앱 코드는 keep-rules.pro 로 이름까지 그대로 둔다.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "keep-rules.pro")
        }
        // 속도 확인용 테스트 빌드: 정식판과 같이 최적화(R8)하고 디버깅을 끈다. 테스트 빌드처럼 [테스트] 앱으로 따로 깔린다.
        // 디버그 빌드는 Compose 가 몇 배 느려 체감 속도를 볼 수 없다. 만들기: :app:assembleGithubQa
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-qa"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    // qa 도 테스트 빌드의 앱 이름([테스트])을 쓴다
    sourceSets.getByName("qa").res.srcDirs("src/debug/res")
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

// Windows에서 두 Robolectric 프로세스가 같은 다운로드 잠금 파일을 동시에 열지 않도록 한다.
tasks.withType<Test>().configureEach {
    if (name == "testPlayDebugUnitTest") mustRunAfter("testGithubDebugUnitTest")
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
    // 플레이로 깐 앱이 플레이에 새 버전이 올라왔는지 확인하고, 앱 안에서 플레이 업데이트 화면을 띄운다(AppUpdater.checkPlay).
    // 권한을 더하지 않는다. 깃허브판은 확인 결과가 늘 '플레이 설치 아님'이라 부르지 않는다.
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    // app-update 가 옛 fragment 1.1.0 을 끌어와 릴리스 lint(InvalidFragmentVersionForActivityResult)가 막는다. 1.3 이상으로 올려 둔다.
    implementation("androidx.fragment:fragment:1.8.5")

}
