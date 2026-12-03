plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.cyclonedx)
}

android {
    namespace = "dev.navalcode.pqlab"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.navalcode.pqlab"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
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

    packaging {
        resources.excludes +=
            setOf(
                "META-INF/versions/**",
                "META-INF/*.DSA",
                "META-INF/*.SF",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
            )
    }

    packaging.resources.merges += "META-INF/LICENSE.md"

    androidResources { localeFilters += listOf("en", "es") }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.compose)
    implementation(libs.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.coroutines)
    implementation(libs.okhttp)
    implementation(libs.bc)
    implementation(libs.bc.tls)
    implementation(libs.datastore)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.ext)
    androidTestImplementation(libs.test.runner)
    debugImplementation(libs.compose.ui.manifest)
}

tasks.cyclonedxDirectBom {
    includeConfigs.set(listOf("debugRuntimeClasspath"))
    componentName.set("PQLab Android demo")
    componentVersion.set("1.1.0")
}
