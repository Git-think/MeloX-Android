# PingFangSC font notice

The app can optionally fetch three PingFangSC static TTF weights (Regular,
Medium, Semibold) into its app-private files directory when the user selects a
font scope that uses the custom family. The files are not committed or bundled
in the APK. The downloader pins the source commit and verifies each font by
SHA-256 before use.

- Upstream repository: <https://github.com/refinec/PingFangSC>
- Pinned commit: `ec0d24064c7573bea6416b00d719d4ba5342a452`
- Files and SHA-256:
  - `PingFangSC-Regular.ttf` — `b869cf204e9ac1cfa405505a2bf33f85e474cd0ba954dc9c09ad2cb6e62bd82b`
  - `PingFangSC-Medium.ttf` — `1028e6f1eea66710015fbef51f98db2480c414fbcf87528a85fef9ef6c69a994`
  - `PingFangSC-Semibold.ttf` — `5c0378b28840c91a5d9c9f6257a60abdff87e4db49fa793f8b2dfd3eae4686ed`
- Total download for these weights: 32,789,332 bytes.
- The source repository includes an MIT `LICENSE` attributed to refinec
  (Copyright (c) 2023 refinec). Its README describes the files as Apple
  PingFangSC fonts but does not include separate Apple font redistribution
  terms. The repository's MIT notice should not be read as independently
  establishing rights in the underlying Apple font data.

This integration is intended for the user's local, on-demand use. The fonts
remain subject to any applicable rights and terms of their underlying source.
Do not redistribute the font files or a build that provisions them unless you
have independently confirmed that you are authorized to do so. Removing the
optional font through Settings deletes its app-private copy; Android's system
font remains the fallback if the download is unavailable or verification fails.
