plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.chess"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.chess"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    packaging {
        jniLibs {
            // The Stockfish UCI binary is packaged as libstockfish_bin.so.
            // Legacy packaging extracts it into nativeLibraryDir, where Android
            // allows the app to execute it.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation("io.socket:socket.io-client:2.1.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}