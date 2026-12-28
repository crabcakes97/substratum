plugins { id("com.android.library") }
android {
    namespace = "com.theartofdev.edmodo.cropper"
    compileSdk = 35
    defaultConfig { minSdk = 14 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
dependencies {
    api("androidx.appcompat:appcompat:1.1.0")
    implementation("androidx.exifinterface:exifinterface:1.0.0")
}
