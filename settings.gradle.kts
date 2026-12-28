/*
 * Copyright (c) 2016-2019 Projekt Substratum
 * This file is part of Substratum.
 *
 * SPDX-License-Identifier: GPL-3.0-Or-Later
 */
include(":app")
include(":cropper-legacy")
project(":cropper-legacy").projectDir = file("third_party/cropper-legacy")
include(":welcome-legacy")
project(":welcome-legacy").projectDir = file("third_party/welcome-legacy")
