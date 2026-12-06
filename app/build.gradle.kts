plugins {
    alias(libs.plugins.android.application)
    // Procesa app/google-services.json y genera los recursos de Firebase
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.sqlite"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.sqlite"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.zxing.android.embedded)
    implementation(libs.zxing.core)
    implementation(libs.play.services.maps)
    implementation(libs.play.services.location)

    // Firebase (BoM gestiona las versiones) + Realtime Database como base de datos externa
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.database)

    // Protocolo MQTT: cliente Eclipse Paho
    implementation(libs.paho.mqtt)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}