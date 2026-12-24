plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.pendia"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.pendia"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "0.4.0"
    }

    // Signatur für den Play Store. Die Werte kommen aus Umgebungsvariablen
    // (GitHub-Secrets), nie aus dem Repository. Fehlen sie, bleibt der Release unsigniert.
    val keystorePath = System.getenv("PENDIA_KEYSTORE_FILE")
    signingConfigs {
        // Fester Test-Schlüssel, damit Test-APKs von GitHub und lokal sich gegenseitig
        // aktualisieren können. Nur für Debug, nie für den Play Store.
        getByName("debug") {
            storeFile = file("debug.keystore")
        }
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("PENDIA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PENDIA_KEY_ALIAS")
                keyPassword = System.getenv("PENDIA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Entfernt ungenutzten Code und ungenutzte Ressourcen
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Jede Testklasse in einem eigenen Prozess: Tests stören sich nicht gegenseitig und laufen parallel.
        unitTests.all {
            it.setForkEvery(1)
            it.maxParallelForks = 2
            it.maxHeapSize = "2g"
            // Robolectric lädt sein Android selbst nach, auch das vom Spiegel
            it.systemProperty("robolectric.dependency.repo.id", "maven-central-spiegel")
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

base {
    archivesName.set("pendia")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
