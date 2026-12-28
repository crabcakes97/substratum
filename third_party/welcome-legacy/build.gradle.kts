plugins { id("com.android.library") }
android {
    namespace = "com.stephentuso.welcome"
    compileSdk = 35
    defaultConfig { minSdk = 14 }
    sourceSets.getByName("main").res.srcDir("src/main/res-public")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
dependencies {
    api("androidx.annotation:annotation:1.1.0")
    api("androidx.appcompat:appcompat:1.1.0")
    api("androidx.preference:preference:1.1.0")
    api("androidx.viewpager:viewpager:1.0.0")
}
