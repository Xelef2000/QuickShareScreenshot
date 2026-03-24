# QuickShare Screenshot

A lightweight Android screenshot capture and share app, designed for e-ink devices.

Launch the app, drag to select the area you want, and send or save it instantly. No clutter, no delay, no color noise -- just fast, high-contrast screen clipping.

## Features

- **Drag-to-select crop** -- No default selection. Draw a rectangle with your finger or pen, then send or save immediately.
- **Auto-send** -- Optionally send the cropped image as soon as you lift your finger, skipping extra taps.
- **Target app** -- Lock sharing to a specific app (e.g. a messaging app) or use the system chooser.
- **E-ink optimized** -- Pure black-and-white UI, no animations, large tap targets, high contrast everywhere.
- **PNG or JPEG** -- Choose your output format with configurable JPEG quality.
- **Save locally** -- Save screenshots to a configurable folder on the device.
- **Minimal permissions** -- Only requests what's strictly needed (overlay, media projection, storage).

## How It Works

1. **Tap the app icon** -- The app captures a screenshot of whatever is on screen and opens the crop editor.
2. **Drag to crop** -- Draw a rectangle over the area you want. Resize via corner/edge handles, move by dragging inside, or tap outside to redraw.
3. **Send or Save** -- Hit **Send** to share via any app, or **Save** to store locally. With *Auto-send* enabled, sharing happens the moment you finish your selection.

## Settings

| Setting | Description |
|---------|-------------|
| **Auto-send after crop** | Immediately send after drawing a selection |
| **Target app** | Send directly to a specific app, or use the system chooser |
| **Keep last images** | Number of recent temp images to keep (0--50, default 5). Old files are cleaned up on next launch so shared images aren't deleted before the receiving app can read them. |
| **Save folder** | Where saved screenshots go (default: `/Pictures/QuickShare/`) |
| **Capture delay** | Time between launch and capture (100--2000 ms) |
| **Image format** | PNG (lossless) or JPEG (smaller files) |
| **JPEG quality** | Compression quality when using JPEG (1--100) |

## Requirements

- Android 10 (API 29) or higher
- Overlay permission (for transparent capture)
- Screen capture permission (media projection)

## Skip the Screen Capture Popup

By default, Android shows a permission dialog every time the app captures the screen. To allow captures permanently without the popup, run this once via ADB:

```bash
adb shell appops set dev.niederer.quicksharescreenshot PROJECT_MEDIA allow
```

To revoke it later:

```bash
adb shell appops set dev.niederer.quicksharescreenshot PROJECT_MEDIA default
```

## Building

```bash
git clone <repo-url>
cd QuickShareScreenshot
./gradlew assembleDebug
```

The APK will be at `app/build/outputs/apk/debug/app-debug.apk`.