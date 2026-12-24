# mytMusic

Native Android music player based on [InnerTune](https://github.com/z-huang/InnerTune). Initial source import and debug builds are managed by GitHub Actions.

## Build progress

<sub>Last checked: 24 December 2026</sub>

- **Latest CI run:** [Build #31](https://github.com/kajo411/mytMusic/actions/runs/51477673808) — failed.
- **Pipeline progress: 67%** — 4 of 6 setup/job stages completed.
- **APK output: 0%** — APK compilation failed, so no installable artifact was produced.
- **Current blocker:** Gradle could not load `com.google.devtools.ksp.gradle.KspTaskJvm` while configuring the Hilt/KSP tasks. KSP/Hilt plugin compatibility still needs to be fixed.

The percentage describes completed CI stages, not overall app development or feature completeness. Progress will be updated when a newer build runs.

## Development

Active development is on the [`feature/jadoodsp-add-only` branch](https://github.com/kajo411/mytMusic/tree/feature/jadoodsp-add-only). The `main` branch is kept separate from ongoing feature work until the beta build is ready for testing and approval.
