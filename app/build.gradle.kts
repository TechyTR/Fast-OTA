plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val generateFastOtaIcon by tasks.registering(Copy::class) {
    from(rootProject.file("assets/Icon.png"))
    into(layout.buildDirectory.dir("generated/res/fastOta/main/drawable-nodpi"))
    rename { "fast_ota_icon.png" }
}

android {
    namespace = "com.nevruz.system.ota"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.nevruz.system.ota"
        minSdk = 33
        targetSdk = 36
        versionCode = 3
        versionName = "1.2.0"
    }
    sourceSets.getByName("main").res.srcDir(layout.buildDirectory.dir("generated/res/fastOta/main"))
    buildFeatures {
        compose = true
        aidl = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

tasks.named("preBuild").configure {
    dependsOn(generateFastOtaIcon)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
