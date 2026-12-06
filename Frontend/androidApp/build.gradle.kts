import java.net.URI
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.supikashi.diplom"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.supikashi.diplom"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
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
    buildFeatures {
        compose = true
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val authBaseUrl = providers.gradleProperty("AUTH_BASE_URL").orElse("").map { value ->
            val baseUrl = value.trim()
            require(baseUrl.isNotEmpty()) { "Set AUTH_BASE_URL to the HTTPS address of the auth API for release builds." }
            val uri = URI.create(baseUrl)
            require(
                uri.scheme.equals("https", ignoreCase = true) && uri.host != null &&
                    uri.userInfo == null && uri.query == null && uri.fragment == null &&
                    (uri.port == -1 || uri.port in 1..65535),
            ) { "AUTH_BASE_URL must be an HTTPS URL without credentials, a query, or a fragment." }
            baseUrl
        }
        variant.manifestPlaceholders.put("authBaseUrl", authBaseUrl)
    }
}
