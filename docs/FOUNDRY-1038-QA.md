# 1038: Authorized legacy launch experiment
The official Substratum template
(https://github.com/substratum/template/tree/c2ea91430d32c788ff9589fc2ba9239041692ace)
checks the OS-reported calling Activity, organization/third-party client support,
approved signatures and optional publisher-side Play Store entitlement. Owning the
theme is necessary for its licensed assets but does not establish that a differently
signed fork is an approved theme client. No original identity or certificate is forged.

1038 adds a direct, explicit theme-launch compatibility check against the installed
theme's own exported Activity, sending the actual Foundry caller identity. A response
is accepted only from the selected launch with matching package, signature result,
unchanged package update timestamp and a verified non-piracy result. It does not
read or store returned key material or force any resource mapping. If the original
Substratum engine is installed, the user can open its normal launcher to retain
its native legacy workflow. A successful authorization is not yet proof of encrypted
resource compile or Android 16/17 mapping support; actual device testing is required.
