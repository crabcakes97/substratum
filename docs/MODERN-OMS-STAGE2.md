# CRONCH Labs — full Substratum modernization, stage 2
Base: original full release-1022 dev tree 83f0847194c5d0adad714fbccd5573323c21be5b, plus the verified Stage 1 patch. Not Substratum Lite.

## Current private QA checkpoint
- Android 12/12L–17 capability detection uses the actual native help output, not SDK assumptions.
- Explicit request for root runs a fixed read-only root identity probe and inventory; the unprivileged scan is the default. No old backend is started on Android 12+ via launcher, old shortcut or automatic boot/profile receiver. Unrecognized SDK returns unavailable.
- Read-only inventory is scoped to the application's AOSP user namespace, parses enabled/disabled/unknown and rejects malformed results. Material You, Android/SystemUI, Settings, fabricated and unknown overlays are inspection-only.
- Registry preview model requires local installation record, correct user and target, independently matched signer/category/mutability, native capabilities, and explicit root. It generates reversible token previews only; no installation record, no apply. The Android diagnostic UI intentionally does not register overlays or execute mutation commands.
- The original pre-12 paths are retained as historic source. Their compatibility was not retested.
- Updated repository and build configuration: Gradle 8.9, AGP 8.7.3, SDK 35, JDK 17, explicit namespace, AIDL/BuildConfig/data binding, source-compatible Java 8, centralized Google/Maven Central and narrow JitPack. Removed obsolete buildSrc formatter/plugin and JCenter; direct pinned dependency coordinates retain older UI libraries pending dependency/source migration. Target SDK 28 is transitional, not a production compatibility claim.
- [Official AGP/Gradle compatibility](https://developer.android.com/build/releases/about-agp) and [Android SDK tools](https://developer.android.com/studio/) used for toolchain.
- 129 Java host assertions passed, including the original seven-version capability checks, malformed inventory, signer/user/category/mutability gates and rollback preview. The new diagnostic Activity and core also compiled independently against official Android API 35 android.jar (15 class files). No APK or device test yet.

## Next gates
1. Complete dependency resolution and actual full original app build. Replace obsolete dependencies only with verified upstream versions or independently migrated implementations. Do not fake artifacts.
2. Migrate manifest/storage/notifications/target API and dynamic receivers; audit secure component routing and prior theme/plugin compatibility.
3. Build a genuine overlay APK with AAPT2 for a controlled test target; inspect idmap/overlayable policy and install via Android package management. Confirm native state and matching signer before any mutation, preserving all platform checks.
4. Record prior selector/user state, apply and verify only explicitly selected app-owned test overlay; verified rollback and device test per API/OEM. Fabricated overlays and system palette modifications remain disabled. No security policy changes.

This is not an Android 12–17 compatibility release, and the original GitHub fork remains unchanged.
