plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "app.halia"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.halia"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        viewBinding = true
        buildConfig = true
    }

    // The service is tested against the same captured screens as the sensors
    sourceSets["test"].resources.srcDir("../detection/src/test/resources")

    testOptions {
        unitTests.isIncludeAndroidResources = true // Robolectric opens the real screens
    }

    // DataStore brings a native library for sharing a file between processes. Halia has only one,
    // and devices with 16 kB memory pages warn about the library when the app opens.
    packaging {
        jniLibs.excludes += "**/libdatastore_shared_counter.so"
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":detection"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}

// Existing v1 code predates ktlint. Its current violations are recorded in a
// baseline so the check only fails on new ones; files are formatted as they
// are moved or rewritten in later migration phases.
ktlint {
    baseline.set(file("ktlint-baseline.xml"))
}
