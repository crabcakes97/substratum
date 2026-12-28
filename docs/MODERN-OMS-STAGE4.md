# CRONCH Labs — Substratum modern OMS stage 4, private QA
Contributor: **crabcakes97 / CRONCH Labs**. Original Projekt Substratum developers and contributors retain full credit and GPL-3.0-or-later licensing. This extends the original full 1022 fork; not Substratum Lite.

Private Stage 2 checkpoint SHA-256 `ac16ea12481162615f5721d851acd1b15516afd5e08e00ac5559c5ee7469c7f6`, upstream dev `83f0847194c5d0adad714fbccd5573323c21be5b`. Stage 4 reconstructed after executor reset.

## Current implementation
- FixtureOverlayContract restricts controlled package identities, explicit named resources and groups, and genuine signer relation. No arbitrary target, fabricated identity, partition placement, actor impersonation, or protected mapping.
- FixtureOverlayTransaction is limited to two QA fixture overlay identities and explicit consent/root/current-user verification. Read before/after, roll back only the same owned verified identity; unknown/changed identity and failed rollback require manual review. Host tests simulate the backend. No real mutation backend wired to UI.
- build-fixtures.py uses AAPT2 35 to compile and verify an owned sample target with public and same-signature groups, an unexposed resource, and two legitimate independently/same-signed fixture overlays. These are temporary, not installed, not actual native idmap verification.
- Existing diagnostic Activity: CRONCH branding, clear change notes and original contributor credits. No enabling, disabling, installing or fabrication in UI. Material You and system overlays unmodified.
- build-qa-apk.sh packages a separate signed diagnostics APK `org.cronch.substratum.modernoms.qa` (min SDK 31, target SDK 35). No original full app, network or install permissions, no legacy services. Test certificate only; future QA rebuilds may need uninstall of this separate package. Does not replace the original app.

## Reproduction
- `JAVA_HOME=<JDK> bash tests/modernoms/run.sh`
- `python qa/modernoms/build-fixtures.py --build-tools <35.0.0> --android-jar <API35> --java-home <JDK> --report <report.json>`
- `ANDROID_JAR=<API35> BUILD_TOOLS=<35.0.0> JAVA_HOME=<JDK> bash qa/modernoms/build-qa-apk.sh <output>`

Expected QA use: install the separate diagnostic APK on an owned device and choose Inspect without root or explicitly request root for read-only scan. No apply buttons; no policy changes. Exact native idmap/target lookup and user-isolated apply/rollback need independent test-device validation. Full original application Gradle build and dependency migration remain pending. No production push.

## Rebuilt verification
Host assertions rerun successfully: 129 prior + 392 Stage 4 = 521. AAPT2 compiled and inspected all three controlled fixture APKs again. Separate diagnostics APK built, signed and verified with APK Signature Scheme v3, aligned, reported min31/target35 and zero requested permissions. Android SDK archives were verified against Google's repository checksums. The installed Java 21 runtime had compiler/JAR modules but no launcher; the portable script falls back to these built-in modules and Java 8 source/target flags when a complete JDK launcher is unavailable. Native device launch, idmap creation, overlay application and full original app build remain unverified. The temporary QA signer changed during reconstruction; the final APK is the one backed up with the final recorded hash.
