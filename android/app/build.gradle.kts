plugins {
    id("com.android.application") version "8.6.1"
    id("org.jetbrains.kotlin.android") version "1.9.25"
}

android {
    namespace = "com.example.pickleballscoreboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.pickleballscoreboard"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "2.3.1"
        resValue("string", "controller_version", "MT Pickle Park $versionName")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
    }

    // Preserve the existing manifest/SDK lint baseline; do not hide new warnings.
    lint {
        baseline = file("lint-baseline.xml")
    }

    // Share the glyph JSON files with the firmware (Spec 03 Section 6).
    sourceSets["main"].assets.srcDirs("../../shared/display_assets")
    sourceSets["test"].resources.srcDirs("../../shared/display_assets", "../../shared/render_fixtures", "../../shared/scoring_fixtures")
}

// Lock the shipped runtime graph without tying host-only tools or test variants
// to a platform-specific resolution. Review the lockfile on dependency updates.
configurations.configureEach {
    if (name == "releaseRuntimeClasspath") resolutionStrategy.activateDependencyLocking()
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // actual asset parsing in pure pixel tests
}
