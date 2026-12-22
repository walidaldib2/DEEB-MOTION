# DEEB MOTION — Product Reference & Implementation Plan

This document translates established Android video-editor patterns into a focused slide-to-motion workflow. It is an implementation guide, not a claim that these features are already available.

## Reference products

- **CapCut** — approachable project flow, preview-first editing, timeline clarity, export presets and practical delivery controls.
- **Alight Motion** — independent layers, keyframes, easing curves, masks and motion blur.
- **VN Video Editor** — precise multi-track timing, clip organization and predictable editing controls.
- **Motion Ninja** — effect-oriented animation controls, masks and compositing ideas.

Reference pages:
- https://play.google.com/store/apps/details?id=com.lemon.lvoverseas
- https://play.google.com/store/apps/details?id=com.alightcreative.motion
- https://play.google.com/store/apps/details?id=com.frontrow.vlog
- https://play.google.com/store/apps/details?id=com.accarunit.motionvideoeditor

DEEB MOTION must not copy their branding, templates, assets or proprietary implementation. The goal is to adopt proven interaction patterns while preserving the user's original slide.

## Product rules

1. Original slide is immutable source media. Never stretch or crop it to satisfy an output aspect ratio.
2. Keep a non-destructive layer model: original image, detected text, manually selected regions, overlays and motion are separate editable records.
3. Every automatic detection must be editable and reversible. Provide manual region selection when OCR or segmentation is uncertain.
4. A preview must render the same timeline and transforms used by export; no fake preview-only effects.
5. Export presets must be capability-checked on the device. Do not promise 4K or a codec profile that the encoder does not support.
6. Arabic text layout must preserve RTL shaping, punctuation, mixed Arabic/Latin runs and line order.

## Planned editing workflow

1. Import a slide and inspect its dimensions.
2. Analyze text regions and visual regions; show confidence and allow corrections.
3. Create independent layer records with source bounds and z-order.
4. Assign per-layer entrance, emphasis and exit animations with keyframes and easing.
5. Edit timing on a multi-track timeline.
6. Preview the composition at the selected output aspect ratio with the entire source visible.
7. Render and validate the MP4, including duration, dimensions, video track and successful playback.

## Engineering gates

- **Build gate:** GitHub Actions assembleDebug must pass.
- **Renderer gate:** use a supported hardware rendering path for MediaCodec input surfaces. Android's MediaCodec documentation warns that Surface.lockCanvas() may fail; use EGL/OpenGL ES rather than assuming Canvas works.
- **Export gate:** drain the encoder through BUFFER_FLAG_END_OF_STREAM, write samples to the actual muxer track index, close all resources safely, and verify output metadata/playback.
- **OCR gate:** use an Arabic-capable OCR engine/model. Tesseract provides Arabic traineddata; OCR detection alone does not remove original glyphs, so background reconstruction and manual correction are separate required stages.
- **Device gate:** test on physical Android devices for memory limits, codec support and file-provider behavior before release.

## Current implementation status

The app currently has an initial Compose import screen and an experimental MP4 export implementation. It does not yet have layer extraction, Arabic OCR, a real keyframe timeline, full animation rendering or device-verified export. Do not distribute an APK as a completed product until all gates pass.
