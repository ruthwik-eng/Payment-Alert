import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Read local.properties so we can inject secrets as BuildConfig fields.
// local.properties is in .gitignore and never committed to VCS.
val localProps = Properties().also { props ->
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { props.load(it) }
}

android {
    namespace = "com.example.paymentalert"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.paymentalert"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        // Expose the Sarvam API key at runtime without hard-coding it in source.
        buildConfigField(
            "String",
            "SARVAM_API_KEY",
            "\"${localProps.getProperty("sarvamApiKey", "")}\""
        )
    }

    buildFeatures {
        buildConfig = true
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    testImplementation("junit:junit:4.13.2")
}
