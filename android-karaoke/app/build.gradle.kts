plugins { id("com.android.application") }

android {
    namespace = "com.homyai.karaoke"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.homyai.karaoke"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.0"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
}
