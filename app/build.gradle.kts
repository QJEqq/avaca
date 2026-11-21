import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

/*
 * Release signing credentials live outside the repository, by default in ~/.avaca-signing/. The
 * keystore is the one thing here that cannot be regenerated: Android identifies an app by its
 * signing key, so losing it means users can never update in place — they would have to
 * uninstall first, losing their servers and settings. Keep a backup somewhere that is not this
 * machine.
 *
 * The location is overridable because the default is a guess about the machine rather than about
 * the project. Point it somewhere else with either:
 *
 *     ./gradlew :app:assembleRelease -Pavaca.signingDir=/path/to/signing
 *     AVACA_SIGNING_DIR=/path/to/signing ./gradlew :app:assembleRelease
 *
 * A missing file is not an error; it just leaves the release build unsigned, so the project still
 * builds anywhere else.
 */
val signingDir: File = providers.gradleProperty("avaca.signingDir")
    .orElse(providers.environmentVariable("AVACA_SIGNING_DIR"))
    .map(::File)
    .getOrElse(File(System.getProperty("user.home"), ".avaca-signing"))

val signingProperties: Properties? = File(signingDir, "keystore.properties")
    .takeIf { it.isFile }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

/*
 * The upload key for Google Play, beside the release key. Play holds the release key itself (handed
 * over once through PEPK, so GitHub and Play builds share one signature) and accepts uploads signed
 * with this one. A separate key, because a leaked upload key can be reset by Google and a leaked
 * app signing key cannot. Absent, the Play bundle is simply left unsigned.
 */
val uploadProperties: Properties? = File(signingDir, "upload.properties")
    .takeIf { it.isFile }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.mydrop.vpn"
    // Compose 1.12 / material3 1.5 publish AAR metadata demanding API 37 to compile against.
    // targetSdk stays at 36 on purpose: opting into new runtime behaviour is a separate,
    // deliberate step from compiling against newer APIs.
    compileSdk = 37

    defaultConfig {
        applicationId = "app.avaca.vpn"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
        // ABI selection lives in `splits.abi` below; the two cannot both be set.
    }

    signingConfigs {
        fun fromProperties(name: String, properties: Properties) = create(name) {
            // `storeFile` is recorded as an absolute path by whichever machine created it, so it
            // points at that machine and nowhere else. When it is not there, the keystore sitting
            // beside the properties file is the one that was meant — which is what makes the
            // credentials directory movable at all.
            storeFile = File(properties.getProperty("storeFile")).let { recorded ->
                if (recorded.isFile) recorded else File(signingDir, recorded.name)
            }
            storePassword = properties.getProperty("storePassword")
            keyAlias = properties.getProperty("keyAlias")
            keyPassword = properties.getProperty("keyPassword")
            // AGP drops v1 by itself here: minSdk 26 is above the API 24 where v2 landed, so the
            // JAR-signing scheme would only add weight and install time.
            enableV2Signing = true
            enableV3Signing = true
        }
        signingProperties?.let { fromProperties("release", it) }
        uploadProperties?.let { fromProperties("upload", it) }
    }

    // Two stores, one app: the same id and the same signature in the hands of the user. The Play
    // build leaves out what Play's policies forbid a VPN client — see StorePolicy and
    // src/play/AndroidManifest.xml. Release signing is per flavour: the GitHub APKs with the
    // release key, the Play bundle with the upload key.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            isDefault = true
            signingConfig = signingConfigs.findByName("release")
        }
        create("play") {
            dimension = "store"
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signed per flavour, above: a signing config here would win over the flavour's.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // One APK per architecture. libbox's native library dominates the download, so a universal
    // APK would make every user carry a second copy of the core they cannot run.
    splits {
        abi {
            // APKs only: a bundle is split per device by Play itself, and AGP refuses to build one
            // while APK splits are on (issuetracker.google.com/402800800).
            isEnable = gradle.startParameter.taskNames.none { it.contains("bundle", ignoreCase = true) }
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        // The core is built for ARM only (tools/build-core.sh), but AndroidX brings x86 libraries
        // of its own. In a bundle they would make Play offer Avaca to x86 devices, where it has no
        // libgojni.so to load. The APK splits above leave them out already; a bundle has no splits.
        jniLibs {
            excludes += setOf("**/x86/**", "**/x86_64/**")
        }
    }
}

/*
 * A profile pulled off a real phone, for RealProfileMigrationCheck to run the id migration over.
 * Gradle's own -D does not reach the test JVM, so it is forwarded here. Absent on every machine
 * that has not pulled one, and the check assumes itself away.
 */
tasks.withType<Test>().configureEach {
    providers.systemProperty("avaca.realProfile").orNull?.let { systemProperty("avaca.realProfile", it) }
    testLogging { showStandardStreams = true }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
        )
    }
}

dependencies {
    // Xray core, wrapped by our own gomobile module in `core-xray/`. Xray ships no mobile binding
    // of its own — there is no published .aar and nothing to fetch from a Maven repo — so this file
    // is produced by `tools/build-core.sh` and exists only on machines that have run it.
    //
    // sing-box's libbox.aar stood here until the port. It was 118 MB against this one's 21, and
    // carrying both would have made every user download two cores to run one.
    implementation(project(":shared"))
    implementation(project(":design"))

    implementation(platform(libs.compose.bom))

    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.graphics.shapes)

    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
