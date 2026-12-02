extension {
    name = "extensions/smartlife.mpe"
}

android {
    namespace = "app.smartlife.extension"

    compileSdk = 36

    defaultConfig {
        minSdk = 24
        // Shown on the in-app settings screen. Semantic release bumps gradle.properties
        // before it builds, so a release carries its own version.
        buildConfigField("String", "PATCHES_VERSION", "\"${rootProject.version}\"")
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    // Used by SignatureSpoof to allow reflection on hidden framework fields.
    implementation(libs.hiddenapi)
}
