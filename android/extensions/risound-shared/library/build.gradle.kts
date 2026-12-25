plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.revanced.extension.shared"
    compileSdk = 34

    defaultConfig {
        minSdk = 30
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly(libs.annotation)
    compileOnly(libs.okhttp)
    compileOnly(libs.protobuf.javalite)
    implementation(project(":extensions:risound-shared:protobuf", configuration = "shadowRuntimeElements"))
    testImplementation("junit:junit:4.13.2")
}
