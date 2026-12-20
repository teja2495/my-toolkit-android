plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Personal builds use the same product name as the Mac apps. No local file disables sync.
val pmProduct = providers.fileContents(rootProject.layout.projectDirectory.file("PMProduct.local.txt"))
    .asText.orElse("").get().trim()
require(pmProduct.matches(Regex("[A-Za-z]*"))) { "Invalid PM product name" }
val pmNamespace = pmProduct.lowercase().ifEmpty { "pm" }

android {
    namespace = "com.tk.myapp"
    compileSdk = 36

    defaultConfig {
        buildConfigField("String", "PM_NAMESPACE", "\"$pmNamespace\"")
        applicationId = "com.tk.myapp"
        buildConfigField("boolean", "PM_INTEGRATION", pmProduct.isNotEmpty().toString())
        // Keep the provider reachable by previously installed clients.
        manifestPlaceholders["pmVaultAuthority"] = "com.tk.myapp.${pmNamespace}vault"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // This is the build in daily use. Debuggable apps let anyone with USB debugging read their
            // private files (the synced PM vault). Turn it on only to attach a debugger.
            isDebuggable = false
        }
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
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.navigation.compose)
    
    // Retrofit for API calls
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    
    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}