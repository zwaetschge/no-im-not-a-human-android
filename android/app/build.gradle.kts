plugins { id("com.android.application") }

android {
    namespace = "ch.plum.noimnotahuman"
    compileSdk = 35
    ndkVersion = "27.3.13750724"   // the NDK tools/build_android_so.sh uses
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "ch.plum.noimnotahuman"
        minSdk = 29
        targetSdk = 35
        versionCode = 5
        versionName = "0.2.2"
        ndk { abiFilters += "arm64-v8a" }
        val isLazy = System.getenv("NINAH_LAZY_JIT") == "1"
        buildConfigField("boolean", "LAZY_JIT", isLazy.toString())
    }
    buildFeatures { buildConfig = true }
    // libmain.so (runtime + lifted game code + DXVK) and libSDL3.so are prebuilt with the NDK from the
    // player's own game files by tools/build_android_so.sh.
    packaging { jniLibs { useLegacyPackaging = true } }
    // Release signing: your own key via NINAH_KEYSTORE (+ _PASSWORD, NINAH_KEY_ALIAS, NINAH_KEY_PASSWORD),
    // otherwise the SDK debug key, which is fine for sideloading.
    val ks = System.getenv("NINAH_KEYSTORE")
    signingConfigs {
        if (ks != null) create("own") {
            storeFile = file(ks)
            storePassword = System.getenv("NINAH_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("NINAH_KEY_ALIAS")
            keyPassword = System.getenv("NINAH_KEY_PASSWORD")
        }
    }
    buildTypes {
        getByName("debug") { isDebuggable = true }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (ks != null) "own" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
