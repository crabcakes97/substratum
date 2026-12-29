/*
 * Copyright (c) 2016-2019 Projekt Substratum
 * This file is part of Substratum.
 *
 * SPDX-License-Identifier: GPL-3.0-Or-Later
 */

import java.io.FileInputStream
import java.io.IOException
import java.util.Properties

plugins {
    id("com.android.application")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")

fun gitHash(): String {
    return try {
        return Runtime.getRuntime().exec("git describe --tags").inputStream.reader().use { it.readText() }.trim()
    } catch (ignored: IOException) {
        ""
    }
}

android {
    namespace = "projekt.substratum"
    compileSdk = 35
    sourceSets.getByName("main").manifest.srcFile(rootProject.file("qa/modernoms/FullAppManifest.xml"))
    buildFeatures {
        dataBinding = true
        aidl = true
        buildConfig = true
    }
    defaultConfig {
        applicationId = "projekt.substratum"
        minSdk = 31
        // Read-only modern QA preview; original manifest retained for reference.
        targetSdk = 35
        versionCode = 1036
        versionName = "1036"
        buildConfigField("java.util.Date", "buildTime", "new java.util.Date(${(System.getenv("SOURCE_DATE_EPOCH")?.toLongOrNull() ?: 0L) * 1000L}L)")
        buildConfigField("String", "GIT_HASH", "\"${gitHash()}\"")

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    if (keystorePropertiesFile.exists()) {
        val keystoreProperties = Properties()
        keystoreProperties.load(FileInputStream(keystorePropertiesFile))

        signingConfigs {
            create("release") {
                keyAlias = keystoreProperties["keyAlias"].toString()
                keyPassword = keystoreProperties["keyPassword"].toString()
                storeFile = file(keystoreProperties["storeFile"].toString())
                storePassword = keystoreProperties["storePassword"].toString()
            }
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".cronchqa.stage18"
            versionNameSuffix = "-foundry"
        }
        getByName("release") {
            isMinifyEnabled = false
            // proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    lint {
        abortOnError = true
        disable += "MissingTranslation"
    }
    packaging { resources.excludes.add("META-INF/*.kotlin_module"); jniLibs.useLegacyPackaging = true; jniLibs.keepDebugSymbols.add("**/*.so") }
}

dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")
    implementation("androidx.appcompat:appcompat:1.1.0")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.palette:palette:1.0.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.10"))
    implementation("cat.ereza:customactivityoncrash:2.2.0")
    implementation("commons-io:commons-io:2.15.1")
    implementation("com.android.tools.build:apksig:8.7.3")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.github.recruit-lifestyle:FloatingView:2.4.4")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.gordonwong:material-sheet-fab:1.2.1")
    implementation("com.jaredrummler:animated-svg-view:1.0.6")
    implementation("com.mikepenz:aboutlibraries:7.0.0@aar") {
        isTransitive = true
    }
    implementation(project(":welcome-legacy"))
    implementation(project(":cropper-legacy"))
    implementation("com.github.thesurix:gesture-recycler:1.8.0")
    implementation("com.github.cachapa:ExpandableLayout:2.9.2")
    implementation("org.zeroturnaround:zt-zip:1.13")
}
