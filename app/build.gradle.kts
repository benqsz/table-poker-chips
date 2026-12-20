import com.android.build.api.variant.HostTestBuilder

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// A release build is given its version as -PappVersionName=1.2.3; without it, a build takes the version being worked on.
val appVersionName = providers.gradleProperty("appVersionName").getOrElse("1.0.0")

// 1.2.3 -> 10203. Must only ever grow, or Android refuses the update.
fun versionCodeOf(versionName: String): Int {
    val match =
        Regex("""^(\d+)\.(\d{1,2})\.(\d{1,2})$""").matchEntire(versionName)
            ?: error("appVersionName must look like 1.2.3 (minor and patch below 100), got '$versionName'")
    val (major, minor, patch) = match.destructured
    return major.toInt() * 10_000 + minor.toInt() * 100 + patch.toInt()
}

android {
    namespace = "app.tablepokerchips"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "benqsz.tablepokerchips"
        minSdk = 26
        targetSdk = 37
        versionCode = versionCodeOf(appVersionName)
        versionName = appVersionName
    }

    buildTypes {
        // Unsigned: the release workflow signs it, so that the APK can be rebuilt from source and compared.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // The tag already names the commit; the embedded git revision would make a build from a source archive differ.
            vcsInfo.include = false
        }
        // The release build signed with the debug key, so that it installs anywhere:
        //   ./gradlew :app:installOptimized
        create("optimized") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Every lint check, and every warning an error. See lint.xml for the few that are off.
    lint {
        checkAllWarnings = true
        warningsAsErrors = true
        abortOnError = true
        lintConfig = file("lint.xml")
    }

    // Do not embed the dependency list blob that only Google Play can read.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

androidComponents {
    // The unit tests do not depend on how the app is built, so they run against the debug build alone.
    beforeVariants { variant ->
        if (variant.buildType != "debug") variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)

    testImplementation(kotlin("test-junit"))
}
