# Legacy Substratum theme variants in Foundry QA 1035

Foundry reads the installed theme package's own declared assets. It does not download paid themes, spoof Android releases, or guess configuration names.

The archived upstream implementation ([Overlays.java](https://github.com/substratum/substratum/blob/83f0847194c5d0adad714fbccd5573323c21be5b/app/src/main/java/projekt/substratum/tabs/Overlays.java), [OverlaysManager.java](https://github.com/substratum/substratum/blob/83f0847194c5d0adad714fbccd5573323c21be5b/app/src/main/java/projekt/substratum/tabs/OverlaysManager.java), [CompilerCommands.java](https://github.com/substratum/substratum/blob/83f0847194c5d0adad714fbccd5573323c21be5b/app/src/main/java/projekt/substratum/common/commands/CompilerCommands.java)) provides the asset layout and selection model.

- The Android/base picker lists the theme's declared `type3_*` choices from its Android metadata. The exact selected base is required for each selected target; there is no silent switch back to default.
- Per-target `type1a/b/c` choices replace corresponding XML values, `type2` adds the selected higher-priority resource root, and selected base resources replace common files of the same relative filename when `type3-common` exists. Default selections retain the default files.
- Unsupported APK asset variants (`type4`), encrypted files, drawable/layout resources, qualified configurations, complex or nonliteral XML, and unavailable targets are not compiled by our public-scalar engine. They remain visible when declared and are reported incompatible. Framework/System UI, split and system targets remain outside this compiler scope.
- The exact immutable selection is carried through confirmation and the existing signing, Android resource-policy and per-target rollback path. No variant choice can change Android's own resource policy.
- Host fixtures are original minimal scalar cases, not copyrighted theme resources. We have not tested Liv Dark itself. Its installed package metadata and the chosen target would be needed for exact compatibility findings.

No third-party theme APK or proprietary resources are included in this repository.
