import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signing secrets live in local.properties, which is gitignored. Keeping them
// out of the build script means the project can be shared without leaking a key.
val releaseProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val releaseStoreFile = rootProject.file(
    releaseProperties.getProperty("release.keystore.file", "release.jks"),
)
val releaseStorePassword = releaseProperties.getProperty("release.keystore.password")

// Signing is optional. Debug builds, unit tests, and CI must work on a fresh
// clone without the gitignored keystore or its password. A release build made
// without them is simply unsigned.
val hasReleaseSigning = !releaseStorePassword.isNullOrBlank() && releaseStoreFile.exists()

android {
    namespace = "com.cleankets.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.cleankets.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseProperties.getProperty("release.key.alias", "cleankets")
                keyPassword = releaseProperties.getProperty(
                    "release.key.password",
                    releaseStorePassword,
                )
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")

            // The app is deliberately small: R8 and resource shrinking are on even
            // in the first release, so the AAB we measure is the AAB users get.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
