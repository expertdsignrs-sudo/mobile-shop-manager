plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    namespace = "com.mobileshop.manager"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mobileshop.manager"
        minSdk = 24
        targetSdk = 34
        // CI passes these (see .github/workflows). The versionCode must only ever go up, or Android refuses the update.
        versionCode = (providers.gradleProperty("appVersionCode").orNull ?: "1").toInt()
        versionName = providers.gradleProperty("appVersionName").orNull ?: "1.0.0"
    }

    // One permanent key for every build, debug and release. It is committed on purpose (no GitHub secrets are used),
    // so it protects nothing against someone with repository access, but it keeps every build signed identically and
    // therefore installable over the previous one without erasing shop data. Never replace this file: phones that have
    // the app installed would refuse updates signed with a different key. See docs/AUTO_UPDATE.md.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime)
    implementation(libs.play.code.scanner)

    testImplementation(libs.junit)
}
