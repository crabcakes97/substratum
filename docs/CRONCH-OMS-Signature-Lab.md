# CRONCH Labs — Android 16 OMS Signature Lab
*An independent Android Runtime Resource Overlay (RRO) study, December 28, 2026.*

This study documents our **controlled, reversible** tests on a Motorola Moto G Stylus 5G (2025) running Android 16. We built our own target APKs and overlays, tested the normal Android Overlay Manager Service (OMS) path, and compared same-certificate and different-certificate results. We also inspected one existing Motorola SystemUI overlay without modifying it.

The practical result is that modern OMS is still useful for legitimately exposed resources, and signing identity genuinely matters where the target specifies a signature policy. This is **not** evidence of a general stock-app or SystemUI theming bypass.

## 1. What we are testing

Android Runtime Resource Overlays replace selected resource values, rather than modifying a target application's executable code. A working overlay is subject to several logically distinct checks:

1. **Build and linkage:** an overlay APK must contain compatible resources, identify its target and, where required, declare the respective overlayable group and resource map.
2. **Package installation:** Android PackageManager checks the APK and its signing/update compatibility. Successfully installing a signed APK does not establish permission to overlay its target.
3. **Resource authorization:** OMS and the idmap implementation establish whether the overlay may map the requested target resources, considering the target's declarations and applicable policy.
4. **User and mutability:** OMS must permit a state change for the requested Android user; an immutable overlay does not become mutable merely because it is visible in a listing.
5. **Visible verification:** the target should actually render the expected resource value. Restore the previous state and verify the visual result.

A successful install alone, a discovered command, or a green connection indicator is not a successful theme application. Read-only evidence and a visible, reversible target result are complementary.

## 2. Baseline: Overlay Foundry 1030

We restored the original Substratum-inspired selection and management workflow for controlled modern RRO tests. Build 1030's tested source is [commit 4fdcd63a259df3b3e35b29f93518681348685d55](https://github.com/crabcakes97/substratum/commit/4fdcd63a259df3b3e35b29f93518681348685d55).

On our own Color Preview fixture, Foundry compiled public scalar values with its on-device AAPT2 toolchain, signed the generated APK, installed it through the normal package-manager path, enabled the overlay through OMS, and disabled it again in Manager. The Moto owner reported all five built-in color presets working and the baseline gray returning after disabling an active preset.

A second controlled theme, CRONCH Duo, contained two individual targets (Canvas and Controls). Each target exposed several public color resources. On the phone, the Canvas target changed purple and the Controls target changed blue when their individual components were applied. This demonstrates separate target selection and mapping, not an atomic multi-target transaction: 1030 did not yet have the promised Select All behavior.

The earlier installer fix was important. We removed a standalone trailing dash from the Android 16 shell package-install argument sequence; this addressed an observed `Unknown option -` failure. It did not change the target resource policy or suppress any package-verification mechanisms.

## 3. Signature Lab design

The experiment was deliberately limited to our own package:

`org.cronch.fixtures.signaturelab`

The target contains two separately displayed color resources, each in its own overlayable group:

```xml
<resources>
    <overlayable name="CronchPublic">
        <policy type="public">
            <item type="color" name="public_accent" />
        </policy>
    </overlayable>
    <overlayable name="CronchSignature">
        <policy type="signature">
            <item type="color" name="signature_accent" />
        </policy>
    </overlayable>
</resources>
```

The public bar starts slate (`#FF607D8B`); the signature bar starts brown (`#FF795548`). Each bar uses its target resource directly and makes the experiment observable without relying solely on a command's return status.

We produced four independently installable APKs. A and B are different, disposable **test** signing identities. We deliberately signed the target and the matching-signature control with A; the mismatched-signature and public controls share B. No OEM credentials are used and private keys are not distributed.

| APK | Package | Target group and intended value | Certificate |
| --- | --- | --- | --- |
| Target | `org.cronch.fixtures.signaturelab` | Two baseline bars | A |
| Positive signature control | `org.cronch.fixtures.signaturelab.sigpositive` | CronchSignature; green | A |
| Negative signature control | `org.cronch.fixtures.signaturelab.signegative` | CronchSignature; different value, expected to be rejected | B |
| Positive public control | `org.cronch.fixtures.signaturelab.publicpositive` | CronchPublic; blue | B |

All APKs passed host APK signature v2 verification. The resource maps, package identities and expected signing relationships were checked on the host before delivering the fixtures. A certificate fingerprint is public verification material; a private signing key is not part of a test report.

### Reproducing the experiment with your own apps

Use a dedicated test device or an emulator, your own target app, and separate disposable local signing certificates. Declare the two overlayable groups in your target as illustrated above. Use a resource-only RRO APK for each test, with the correct target package, target group and resource mapping. Build all four APKs with compatible Android SDK build tools, then sign them with the A/B matrix above; keep the certificate relationships constant through the experiment.

Use the Android SDK's `apksigner verify --verbose --print-certs <your-test.apk>` locally on every APK, compare the public certificate digests, and inspect the linked overlay resources. The Android 11+ resource-map form is described in the [AOSP RRO documentation](https://source.android.com/docs/core/runtime/rros).

> Reproduction requires building your own signed fixture set or having an authorized copy of the original lab APKs. This article intentionally does not distribute the private signing keys, stock vendor APKs, raw device screenshots, or device identifiers.

### Owner-authorized lab-only device procedure

The commands below refer **only** to the three CRONCH Signature Lab overlays. They assume an already authorized ADB session to a test device, the intended Android user identified as user 0, all four fixture APKs installed normally, and all three lab overlays initially disabled. If the baseline differs, record it and do not proceed until the fixture state is understood. Do not substitute unrelated or system overlay packages for these examples.

```sh
adb shell cmd overlay list --user 0 org.cronch.fixtures.signaturelab
```

Apply the matching-certificate positive control; inspect the signature bar, then disable only that overlay and inspect the original brown value:

```sh
adb shell cmd overlay enable --user 0 org.cronch.fixtures.signaturelab.sigpositive
adb shell cmd overlay disable --user 0 org.cronch.fixtures.signaturelab.sigpositive
```

For the mismatched-certificate negative control, request the normal state change once. A rejection or absent visual change is useful information. Do not force a rejected change. Inspect the live listing and restore the initially disabled state if necessary:

```sh
adb shell cmd overlay enable --user 0 org.cronch.fixtures.signaturelab.signegative
adb shell cmd overlay list --user 0 org.cronch.fixtures.signaturelab
```

Finally, apply the different-certificate public control and inspect the public bar. Restore by disabling that exact overlay and recheck the baseline:

```sh
adb shell cmd overlay enable --user 0 org.cronch.fixtures.signaturelab.publicpositive
adb shell cmd overlay disable --user 0 org.cronch.fixtures.signaturelab.publicpositive
adb shell cmd overlay list --user 0 org.cronch.fixtures.signaturelab
```

An Android service may deny even these commands depending on caller authorization, device configuration, or the actual user. That is an expected test outcome worth documenting, not a reason to force a state change.

## 4. Results on the Android 16 Moto

| Case | Physical observation | Conclusion limited to this fixture |
| --- | --- | --- |
| Same signing certificate, signature policy | Signature bar changed from brown to green; after disable it returned to brown. | Matching signer passed the positive test and restoration was confirmed. |
| Different signing certificate, signature policy | Signature bar remained brown after the attempted enable. | Negative control showed no replacement of the signature resource. No exact rejection log is asserted here. |
| Different signing certificate, public policy | Public bar turned blue. | Different signer successfully affected the exposed public resource. The restore command was provided, but a final restored color was not explicitly confirmed in the test report. |

The positive and negative signature cases share a target resource, so signing identity is the relevant controlled difference. The different-signer public case confirms that matching the target certificate is not a universal requirement for every correctly exposed public resource. This does not prove that other third-party targets will expose the same resource policy, nor that every theme format works.

## 5. Interpreting policy and idmap correctly

A target's `overlayable` declarations are its resource-specific policy boundary. In the AOSP model:

- **public** permits a qualifying overlay without requiring matching target signing identity.
- **signature** requires the target's signing identity.
- **actor** uses the designated overlay actor's signing identity.
- **config_signature** uses the configured overlay-signing identity.
- **system / vendor / product / oem / odm** describe policy conditions tied to the actual installed partition.

These are real eligibility requirements enforced by Android. A group or policy name is not a self-granted permission. If multiple permitted alternatives are declared for a resource, one matching condition can be enough; if no alternative is satisfied, the attempt remains ineligible. A target with no `overlayable` declaration should not be presumed public. Installation, target authorization and overlay state are separate questions.

The idmap represents the authorized resource-ID relationship between target and overlay. A mapping that already exists for a platform-supplied overlay is not a transferable authorization to create a new overlay, and it does not mean another APK with the same package or resource names can inherit that policy.

## 6. Read-only Motorola SystemUI inspection

The device owner also inspected the platform-provided Motorola navigation artwork overlay, `com.motorola.systemui.overlay.moto.sysbar`, associated with the SystemUI target.

The observed dump contained:

- `mIsMutable = false`
- No target overlayable group name (no `targetOverlayableName`)
- Four existing idmap drawable mappings associated with the accessibility button, back, home and recents icons

The owner separately observed an active stock three-button navigation overlay that targets the package `android`. These are different target/overlay identities, not a single generic navigation overlay.

The finding shows that an existing configured overlay can map navigation artwork while being immutable at runtime. It cannot be treated as a normal enable/disable candidate, and its existing maps do not establish policy eligibility for a newly generated replacement. No stock configuration or resource authorization checks were altered in this inspection. We did not disable or modify the Motorola overlay, patch SystemUI, or claim that its four drawables can be independently rethemed.

## 7. Foundry's next iteration

The [1031 source checkpoint](https://github.com/crabcakes97/substratum/commit/7c37423d843cfda8061501d369f3f9439c0b6ed5) is a new QA iteration, **not additional physical-test evidence**. The source work aims to support:

- More expressive per-component and multi-target selection with explicit eligibility and per-overlay outcomes.
- Per-user inventory and read-only certification of the active Root or Shizuku backend.
- Scoped state changes for actual selected mutable entries, with an original-state record and restore rather than broad stock-overlay changes.
- A local Material You showcase with simulated system widgets and existing test fixtures, clearly distinct from actually modifying the device SystemUI.

The official [Shizuku API](https://github.com/RikkaApps/Shizuku-API) explains the different execution identities of the owner-approved root and ADB shell services. Shizuku is a way to obtain an authorized execution context, not a way to override the target's resource policy; shell UID 2000 is not root UID 0. Selected operations still go through Android's ordinary native interfaces.

Future work should verify the 1031 integration on physical devices, including connection lifecycle, rootless capability reporting, multi-target outcomes and exact restoration. A capability probe should not become an automatic attempt to change stock overlays. We cover broader devices and additional policy types only after controlled test evidence exists.

## 8. Owner-reported Xiaomi Android 17 / HyperOS test, 28 December 2026

The owner installed the signed Foundry 1031 QA build on a Xiaomi 15 Pro running a reported Android 17 HyperOS build. The app opened, detected native overlays and displayed the showcase. In the controlled Color Preview target the Rose (pink) preset changed the displayed color while root was available. The owner then reported a successful disable through Shizuku after denying Foundry's own root access. Shizuku had previously been started as root; a subsequent wireless debugging session was discussed, but the service's actual UID 2000 was not explicitly recorded at the successful state change. This is promising evidence for Shizuku-backed operation, not an independently verified pure-ADB-shell result. The three-case Signature Lab was subsequently tested on Xiaomi (see section 9).

The owner also noticed that several system-overlay checkboxes were displayed even when the exact native dump rejected the item as immutable. This exposed an inventory-versus-control UI inconsistency, not proof of a system resource policy failure. Foundry 1032 prechecks the exact mutable entry before showing selection controls; unknown or unverified entries remain read-only, and the native backend checks again at execution. Bulk selection is limited to confirmed eligible visible theme overlays; system/OEM entries are never implicitly included. The original-state journal and explicit scope confirmation remain intact. The showcase now exposes the verified Color Preview target's actual compile/apply, enable and disable actions alongside clearly simulated system-widget previews. These 1032 changes are source/host-check work until built and device-tested.

## 9. Owner-reported Xiaomi 1032 Signature Lab test and 1033 QA follow-up

The owner reported the public-positive and matching-signature controls visibly changed to blue and green, respectively. Manager multi-selection, enable and disable were also reported working. The deliberately different-signer signature-policy overlay stayed UNKNOWN (native list marker `---`). Its explicit read-only dump returned `cmd: Failure calling service overlay: Failed transaction (2147483646)`. This shows that the individual dump transaction did not provide an exact state. It does not establish whether idmap was missing, the target was unavailable, or another vendor/service failure occurred, and it is not proof of the exact policy-rejection mechanism. The controlled negative did not demonstrate a successful protected resource change. The reported Manager screenshot displayed Root (su); no confirmed pure shell UID 2000 result is claimed.

1033 keeps any `---` row read-only while probing the exact listed identity: a successful matching dump can explain `STATE_NO_IDMAP`, `STATE_MISSING_TARGET`, or other known state; a failed Binder transaction is reported separately as unresolved. No failed overlay is forced or retried continuously. Modern Manager and theme detail use deterministic full-size action-button visibility to address the owner-reported intermittent tiny action icon while preserving the original circular menu. This QA source/host follow-up still requires physical verification.

## 10. Subsequent Xiaomi 1033 observations and 1034 follow-up

The owner supplied an Android 17/API 37 Xiaomi screenshot in which the deliberately different-signer signature-policy overlay was diagnosed read-only as `STATE_NO_IDMAP`. This establishes that Android reported no resource mapping for that exact overlay at inspection time; it does not establish why it is absent. A separate Settings screenshot reported a connected Shizuku shell UID 2000 session, but did not tie an overlay operation to that session, so a successful rootless effect is not yet asserted.

The owner found 1033's app-local appearance did not visibly change on the phone. 1034 replaces the previous optional context-resource override with direct app-owned roles in the representative screens and persists the exact selected accent. The real theme compiler continues to target only the signed public Color Preview fixture for palette application. No system-wide palette write is introduced. Native Manager and Priorities now use compact labels while exact identifiers and diagnostics remain available via overlay detail review. Eligibility checks, confirmed selected operations and the scoped original-state journal remain unchanged. This 1034 update still requires physical testing.

## References and credit

- Android Open Source Project: [Runtime resource overlays](https://source.android.com/docs/core/runtime/rros) — overlay declaration, authorization, configuration, per-user state and idmap.
- RikkaApps: [Shizuku API and developer guide](https://github.com/RikkaApps/Shizuku-API).
- [Substratum original project](https://github.com/substratum/substratum) and its contributors.

Independent experiments and modernization by **CRONCH Labs / crabcakes97**, preserving the original project and upstream contributors' credit. Findings apply to the tested fixture APKs, Android user and device state, not to arbitrary OEM resources, other target applications or all Android releases.
