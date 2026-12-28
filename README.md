![CRONCH Labs](https://github.com/crabcakes97/CRONCH-Labs/blob/main/assets/cronch-labs.png?raw=true)

# Overlay Foundry by CRONCH Labs 🐔

A modernization of **Projekt Substratum**, preserving its original application design, source history and developer credits. CRONCH Labs / crabcakes97. Original and modified Substratum code is GPL-3.0-or-later; see LICENSE.txt and individual third-party licenses.

## Modern Android QA

**1030 source QA:** fixes the Android 16 PackageManager `Unknown option -` error by using the documented size-only stdin install form. 1029's physical launch on a Moto Android 16 confirmed the startup fix and five preset cards; 1030 retains that layout and uses a single giant chicken in the Manager/Priorities empty states. The installer still validates the exact signed resource APK, root grant, package/user and native OMS state. 1030 has a separate QA app identity; ordinary device install/apply testing is pending. See [stage11 notes](docs/foundry-stage11.md).

- Original theme cards and circular action sheet: compile/install/apply, enable, disable, per-target color choices and native Manager.
- Automatic root verification through the user's normal superuser provider; no root bypass. Root-backed install is limited to an explicitly selected, locally compiled, resource-only and independently signature-verified Overlay Foundry APK, using Android's normal PackageManager and OMS. Android retains overlayable and signature policy enforcement.
- Native Android ARM64 AAPT2 supports **ordinary installed nonsplit targets with public overlayable unqualified scalar resources** (literal colors, dimensions, integers, booleans and simple strings). Compatibility with protected targets (including SystemUI, Settings and framework resources), complex legacy variants, and additional overlay policies is **under active research**, not yet supported or solved in this build. Android retains its native overlayable and signature authorization rules; future compatibility work will investigate authorized overlayable resources, not bypass these rules. Shizuku/wireless transport is a roadmap item, not implemented.
- **Physical 1026 Moto Android 16 QA:** native AAPT2 compile/sign/install, blue #4C9DFF enabled, disable restored gray #777777, pink #FF77B7 and green #42C878 compiled and enabled, plus root verification. **1027** adds Overlay Foundry branding/icon, original floating action menus, one-confirmation native package install/apply and rollback, and corrected settings. 1027 has compiled successfully and passed host verification; its new automatic transaction still needs a physical test. The previous manual compiler test is not proof of the new transaction or all legacy themes.

## Material You research

Stock Material You palette behavior and authorized palette customization are being studied separately from APK overlays. System-owned and foreign overlays remain inspection-only in 1027; no global palette writes are implemented. Future work will investigate device-specific authorization, behavior across wallpaper and contrast changes and reboot, and a verified, user-confirmed restore of only the exact overlays created and owned by Foundry. This is research, not a promised or verified feature.

## Reproducible source-only checkout (development)

This QA branch carries source and original licensed project resources, not a public QA APK, signing keys, private test binaries or newly redistributed native executables.

1. Use JDK 21, Android SDK Platform 35 and Build Tools 35.0.0 (also install 34.0.0 for AGP), Gradle wrapper 8.9. Original third-party sources are retained with Apache-2.0 license and exact provenance in third_party/.
2. To prepare the Android arm64 compiler binaries locally, install Python 3, curl, dpkg-deb, readelf and **patchelf 0.18.0**, then run: python3 qa/modernoms/bundle-android-aapt2.py /tmp/foundry-native /path/to/patchelf. This downloads the pinned official Termux packages, verifies SHA-256 before extracting, packages the exact dependency closure and emits hashes/redistribution notices. Native source and binary provenance: https://github.com/termux/android-build-tools plus linked upstream providers in the lock and license assets. None of the newly bundled native binaries are committed here; they are reproducible pinned inputs.
3. Optional controlled color fixtures: run python3 qa/modernoms/prepare-local-test-fixtures.py --build-tools "$ANDROID_HOME/build-tools/35.0.0" --android-jar "$ANDROID_HOME/platforms/android-35/android.jar" --java-home "$JAVA_HOME". It builds source-only test fixtures and updates their pins to your independently generated certificate. A fresh development signing key cannot update an earlier private test fixture because Android correctly rejects a mismatched signer.
4. Build ./gradlew :app:assembleDebug; QA is an isolated package and needs its own normal root grant once. The previously installed 1026 app and generated overlay are not overwritten or touched. Disable its old test overlay first if testing the same CRONCH Color Preview target.
5. Run bash tests/modernoms/run.sh for host core OMS tests and python3 tests/modernoms/check_foundry_stage11.py and python3 tests/modernoms/check_startup_theme.py for source/ELF guards. The native Android runtime still needs a supported physical device.

Current QA scope: no package-manager policy bypass, no system partition writes, no root exploit, and no changes to protected or otherwise unauthorized overlay targets. Broader compatibility remains a research goal subject to native Android authorization and testing.

## Original Projekt Substratum README and attribution

![Alt text](https://i.imgur.com/HS3E6Vb.png)

# substratum development branch [![Build Status](https://travis-ci.org/substratum/substratum.svg?branch=dev)](https://travis-ci.org/substratum/substratum)
A new theme manager based off Sony's Overlay Manager Service and Resource Runtime Overlay. This is the official repository of the substratum theme engine.

# team code review
To submit a code patch towards any platform applications, please direct them all to our Gerrit code review!
https://substratum.review
