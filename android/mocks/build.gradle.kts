// Stand-in apps for testing NEXUS. All content is invented. Never part of the NEXUS APK.
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "dev.nexus.mock"
    compileSdk = 34
    defaultConfig { applicationId = "dev.nexus.mock"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    flavorDimensions += "app"
    productFlavors {
        listOf("gmail" to "Mock Gmail", "whatsapp" to "Mock WhatsApp", "slack" to "Mock Slack", "linkedin" to "Mock LinkedIn",
            "bank" to "Mock Bank", "amazon" to "Mock Amazon", "instagram" to "Mock Instagram", "news" to "Mock News").forEach { (id, label) ->
            create(id) { dimension = "app"; applicationIdSuffix = ".$id"; manifestPlaceholders["label"] = label }
        }
    }
}
