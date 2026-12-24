# JadOO DSP integration

This branch is scoped to the seven requested features only:

- Tube Warmth
- Analog Bass Engine
- Hi-Res Upscaler
- HDR Dynamic
- Surround+
- Dynamic Bass Feedback
- JadOO Mobile Bass

The upstream JadOO implementation is a full audio-processing service, not a drop-in effect.
Integration must preserve the app's minSdk 24 and Media3 audio-session lifecycle.
Do not expose controls as functional until they are connected to a real processing path.
