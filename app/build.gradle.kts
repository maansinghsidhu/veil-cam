import com.diffplug.spotless.LineEnding
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.spotless)
}

android {
    namespace = "io.appfactory.veilcam"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.appfactory.veilcam"
        minSdk = 26
        targetSdk = 35
        versionCode = 10000
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "BILLING_ENABLED", "false")
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            "\"${project.findProperty("GOOGLE_WEB_CLIENT_ID") ?: ""}\"",
        )
    }

    // Reproducible F-Droid builds: omit encrypted Google dependency block
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        noCompress += listOf("traineddata")
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("foss") {
            dimension = "distribution"
        }
        create("play") {
            dimension = "distribution"
            applicationId = "com.veilcam"
            buildConfigField(
                "String",
                "FIREBASE_AUTH_TENANT_ID",
                "\"${project.findProperty("FIREBASE_AUTH_TENANT_ID") ?: ""}\"",
            )
            buildConfigField(
                "String",
                "FIRESTORE_DATABASE_ID",
                "\"${project.findProperty("FIRESTORE_DATABASE_ID") ?: ""}\"",
            )
        }
    }

    val keystorePropsFile = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystorePropsFile.exists()) {
            val props = Properties().apply { keystorePropsFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = false
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

spotless {
    lineEndings = LineEnding.UNIX
    kotlin {
        target("src/**/*.kt")
        ktlint("1.4.1").editorConfigOverride(
            mapOf(
                "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
                "max_line_length" to "120",
            ),
        )
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint("1.4.1")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.exifinterface)
    implementation(libs.zxing.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // FOSS: 100% open-source Apache-2.0 Tesseract OCR (zero Google/Firebase blobs)
    "fossImplementation"(libs.tesseract4android)

    // Play: Bundled ML Kit OCR & Barcode + Credential Manager + Firebase Auth + Firestore
    "playImplementation"(libs.mlkit.text.recognition)
    "playImplementation"(libs.mlkit.barcode.scanning)
    "playImplementation"(libs.guava.android)
    "playImplementation"(libs.androidx.credentials)
    "playImplementation"(libs.androidx.credentials.play.services.auth)
    "playImplementation"(libs.google.identity.googleid)
    "playImplementation"(platform(libs.firebase.bom))
    "playImplementation"(libs.firebase.auth)
    "playImplementation"(libs.firebase.firestore)
    "playImplementation"(libs.kotlinx.coroutines.play.services)
    "playImplementation"("com.google.android.play:review-ktx:2.0.2")

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}

val requestedTasks = gradle.startParameter.taskNames
val wantsPlayPlugins =
    requestedTasks.isEmpty() ||
        requestedTasks.any {
            it.contains("Play", ignoreCase = true) ||
                it.equals("check", ignoreCase = true) ||
                it.endsWith(":check", ignoreCase = true)
        }
if (file("src/play/google-services.json").exists() && wantsPlayPlugins) {
    apply(plugin = "com.google.gms.google-services")
}
tasks.configureEach {
    if (name.contains("Foss", ignoreCase = true) && name.contains("GoogleServices", ignoreCase = true)) {
        enabled = false
    }
}
