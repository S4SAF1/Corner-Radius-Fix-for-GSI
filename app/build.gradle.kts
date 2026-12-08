plugins {
    id("com.android.application")
}

android {
    namespace = "com.fix.cornerradius"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fix.cornerradius"
        minSdk = 31
        targetSdk = 36
        versionCode = 7
        versionName = "7.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly("de.robv.android.xposed:api:82")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core:1.15.0")
}
