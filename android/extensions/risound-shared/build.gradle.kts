dependencies {
    implementation(project(":extensions:risound-shared:library"))
    compileOnly(libs.okhttp)
}

android {
    defaultConfig {
        minSdk = 23
    }
}
