plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.android.notepad"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.android.notepad"
        minSdk = 35
        targetSdk = 37
        versionCode = 3
        versionName = "5.0"

        testApplicationId = "com.example.android.notepad.tests"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        signingConfig = signingConfigs.getByName("debug")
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    useLibrary("android.test.runner")
    useLibrary("android.test.base")
    useLibrary("android.test.mock")
}

dependencies {
    implementation(libs.androidx.recyclerview)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
