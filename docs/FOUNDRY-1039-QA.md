# Overlay Foundry 1039 private QA

Kyle's Xiaomi screenshot showed a green CULR draft but greyed-out Apply and Restore.
The UI required a manual inspection and did not observe the Manager's verified backend callback.
This build automatically inspects when the common authorization scan verifies root or Shizuku,
invalidates preview state when the backend is lost or changes, shows the backend and the actual
compatibility result by Apply, and makes the Shizuku control reflect connection state.

The platform eligibility check, Android color preference CAS and independent restore journal are unchanged.
Restore is available only for an existing saved palette and a verified compatible backend.
System palettes remain separate from ordinary OMS theme operations; no synthetic success.
The actual Xiaomi/Motorola Material You response remains a physical-device test.
