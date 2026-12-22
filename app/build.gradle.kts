import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "net.bombonato.mcpushtester"
    compileSdk = 36

    defaultConfig {
        // O run.sh passa -PappPackage=<package_name do google-services.json> para o app casar com o
        // Firebase do usuário (o App ID do Firebase é atrelado ao nome do pacote).
        applicationId = (project.findProperty("appPackage") as String?)?.takeIf { it.isNotBlank() }
            ?: "net.bombonato.mcpushtester"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // MobilePush SDK — Marketing Cloud Engagement (ExactTarget).
    // 11.1.0 = linha 11.x usada pelo app de referência oficial (LearningApp) e já traz
    // push, inbox, in-app messages e analytics.
    implementation("com.salesforce.marketingcloud:marketingcloudsdk:11.1.0")

    // Opcionais do SDK: só são usados se Geofence / Proximity estiverem habilitados.
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.altbeacon:android-beacon-library:2.20")

    // FCM (o SDK o traz de forma transitiva; declaramos para usar FirebaseApp/FirebaseMessaging).
    implementation(platform("com.google.firebase:firebase-bom:34.6.0"))
    implementation("com.google.firebase:firebase-messaging")

    // UI (Jetpack Compose) — mesma BOM que o SDK referencia.
    implementation(platform("androidx.compose:compose-bom:2025.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.core:core-ktx:1.17.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
