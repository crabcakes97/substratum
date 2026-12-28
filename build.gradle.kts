/*
 * Copyright (c) 2016-2019 Projekt Substratum
 * SPDX-License-Identifier: GPL-3.0-Or-Later
 */
import org.gradle.api.tasks.wrapper.Wrapper

buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.7.3")
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
        maven(url = "https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\..*") }
        }
    }
}

tasks.named<Wrapper>("wrapper") {
    gradleVersion = "8.9"
    distributionType = Wrapper.DistributionType.BIN
}
