plugins { id("com.android.application") }
val kleidi = providers.gradleProperty("msaKleidiAI").orElse("OFF")
require(kleidi.get() in listOf("ON", "OFF"))
android {
    namespace = "com.ifxhelper.nexus"
    compileSdk = 36
    ndkVersion = "29.0.13113456"
    defaultConfig {
        applicationId = "com.ifxhelper.nexus"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "8.0.0-staging"
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild { cmake { arguments += listOf("-DMSA_KLEIDIAI=${kleidi.get()}", "-DANDROID_STL=c++_shared") } }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.31.6" } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    sourceSets.getByName("main").assets.srcDir(rootProject.file("../../android-assets"))
}

