plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val googleWebClientId = providers.gradleProperty("nexusGoogleWebClientId").orElse("").get()
require(googleWebClientId.matches(Regex("[A-Za-z0-9._-]*")))
android {
    namespace = "dev.nexus.hub"
    compileSdk = 34
    defaultConfig {
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"" + googleWebClientId + "\"")
         applicationId = "dev.nexus.hub"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "0.1" }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets["test"].resources.srcDir("../../packages/contracts/assets")
    sourceSets["main"].assets.srcDir("../../packages/contracts/assets")
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.core:core:1.13.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.4.0")
    testImplementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}
