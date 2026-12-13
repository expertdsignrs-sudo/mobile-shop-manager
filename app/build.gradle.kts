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

        // Public certificate fingerprints the in-app updater trusts (see update/ and docs/KEY_ROTATION.md).
        val updateDir = rootProject.file("update")
        fun fingerprint(name: String): String =
            updateDir.resolve(name).takeIf { it.exists() }?.readText()?.trim()?.lowercase()
                ?.takeIf { Regex("[0-9a-f]{64}").matches(it) } ?: ""
        val rotationMinSdk = Regex("\"rotationMinSdk\"\\s*:\\s*(\\d+)")
            .find(updateDir.resolve("policy.json").readText())?.groupValues?.get(1) ?: "28"
        buildConfigField("String", "LEGACY_CERT_SHA256", "\"${fingerprint("legacy-cert.sha256")}\"")
        buildConfigField("String", "CURRENT_CERT_SHA256", "\"${fingerprint("signing-cert.sha256")}\"")
        buildConfigField("int", "ROTATION_MIN_SDK", rotationMinSdk)
    }

    // Signing: nothing secret lives in this repository.
    //  - Debug builds are a separate app (".debug" suffix) signed with the standard Android debug key that Gradle
    //    creates on each machine. They can never be installed over, or be mistaken for, a real release.
    //  - Release builds come out UNSIGNED. .github/workflows/release.yml signs them with apksigner, using the
    //    keystores and passwords from GitHub Secrets, and refuses to release if a secret is missing.
    // See docs/KEY_ROTATION.md.
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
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
        buildConfig = true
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
