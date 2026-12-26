plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

// Online login + Drive backup switch on automatically when app/google-services.json exists.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Signing: the key is never stored in this repo. GitHub Actions writes it from the repository
// secrets (KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) to app/release.keystore.
// On your own computer, put the keystore at app/release.keystore and set the same three values as
// environment variables. Without a key the build still works, unsigned (release) or debug-signed.
val keystoreFile = file(System.getenv("LINKBIN_KEYSTORE") ?: "release.keystore")
val storePass: String? = System.getenv("KEYSTORE_PASSWORD")
val keyAliasName: String? = System.getenv("KEY_ALIAS")
val keyPass: String? = System.getenv("KEY_PASSWORD") ?: storePass
val canSign = keystoreFile.exists() && storePass != null && keyAliasName != null

// Version scheme: the middle number always stays zero — 1.0.0, 1.0.1, 1.0.2, ... then 2.0.0, 2.0.1, ...
// (0.1.0 and 0.1.1 were renumbered to 1.0.0 and 1.0.1.) A tag such as v1.0.2 sets versionName 1.0.2 and
// versionCode 10002, so every new tag installs as an update over the old 0.1.x builds (codes 101-103).
// Builds without a tag use the values below.
val tagVersion: String? = System.getenv("LINKBIN_VERSION")?.removePrefix("v")?.takeIf { it.isNotBlank() }
val appVersionName = tagVersion ?: "1.0.2"
val appVersionCode = tagVersion?.let { t ->
    val p = t.split('.', '-').mapNotNull { it.toIntOrNull() } + listOf(0, 0, 0)
    p[0] * 10000 + p[1] * 100 + p[2]
} ?: 10004

android {
    namespace = "com.blacklabs.linkbin"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.blacklabs.linkbin"
        // Android persists enabled launcher aliases across upgrades by fully qualified name.
        manifestPlaceholders["launcherNamespace"] = "com.blacklabs.datashelf"
        minSdk = 24
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (canSign) {
            create("release") {
                storeFile = keystoreFile
                storePassword = storePass
                keyAlias = keyAliasName
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (canSign) signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi"
        )
    }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        resources.excludes += "/META-INF/DEPENDENCIES"
        resources.excludes += "/META-INF/INDEX.LIST"
        resources.excludes += "/META-INF/LICENSE*"
        resources.excludes += "/META-INF/NOTICE*"
        resources.excludes += "/META-INF/io.netty.versions.properties"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.vm.compose)
    implementation(libs.lifecycle.rt.compose)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.browser)
    implementation(libs.biometric)
    implementation(libs.fragment)

    // Accounts (Google, Facebook, Microsoft, GitHub, X, Yahoo, Apple, email) and Drive backup
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-auth")
    // chat between LinkBin users (free Spark plan: Firestore only)
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // v0.1: video player + video editor, photo orientation, video thumbnails
    implementation("androidx.media3:media3-common:1.4.1")
    // automatic backups in the background
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // lets Android pre-compile the app's hot code on install (faster start and scrolling, also outside Play Store)
    implementation("androidx.profileinstaller:profileinstaller:1.3.1")
    // archives: 7z, tar, gz, bz2, xz (commons-compress + xz) and RAR (junrar)
    implementation("org.apache.commons:commons-compress:1.21")
    implementation("org.tukaani:xz:1.9")
    implementation("com.github.junrar:junrar:7.5.5")
    // QR scanner for 2FA codes
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-effect:1.4.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("io.coil-kt:coil-video:2.6.0")
    // signs cloned APKs (v1 + v2) with the on-device clone key
    implementation("com.android.tools.build:apksig:8.5.2")
}
