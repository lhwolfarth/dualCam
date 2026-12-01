# DualCam Enhanced 1.0.1

## Build 7

- Shows the latest published capture next to the shutter, including a play marker for videos. Reloads from MediaStore after restart and after each save or deletion.
- Opens an in-app viewer with horizontal navigation, playback, Android sharing and editing intents, and deletion. The camera session pauses while the viewer is open.
- Keeps the build 6 automatic single-file saving in `DCIM/dualCam`, visible to Samsung Gallery.
- Replaces launcher and adaptive icon resources with the supplied artwork adapted from the received JPEG; raises versionCode to 7.
- Android build and unit tests passed. Device-specific Samsung Gallery and editor behavior still requires testing on a Galaxy S20 FE.

## Build 6

- Locks the exact current display rotation during video recording, including landscape with the top of the phone to the right. Refreshes the display rotation at the shutter press.
- Uses automatic orientation for photos and video; removes orientation selectors from the preview and settings.
- Saves one composed photo or MP4 directly to the phone gallery in `DCIM/dualCam`, without a confirmation dialog or separate in-app gallery. Removes raw feed recording and deletes finished video cache files after successful publication.
- Publishes MediaStore assets only after complete writing and removes incomplete entries on failure.
- Raises versionCode to 6; uses the preserved signing key.

## Build 5

- Fixes recording failure at any duration: the EGL input to MediaRecorder now uses absolute monotonic timestamps. Android's surface encoder rejects relative timestamps that precede its recording start, then subtracts its own start time before muxing accepted frames.
- Stops submitting frames before finalization, keeps the EGL input surfaces connected until MediaRecorder writes EOS and finishes the MP4, and reports the real stop error with the number of frames submitted.
- Adds regression tests for the MediaRecorder timestamp clock domain and monotonically increasing presentation times.
- Raises versionCode to 5 so this APK upgrades build 4 with the same signing key.

## Build 4

- Reverses the relative landscape texture turn to correct upside-down camera images on the Galaxy S20 FE.
- Adds a Retrato / Paisagem / Auto selector directly over the live preview for the active photo or video mode. Choices remain independent and cannot change during recording.
- Raises versionCode to 4 for an in-place update of build 3 with the preserved signing key.

## Build 3

- Corrects the sideways, stretched camera preview caused by applying sensor rotation twice and calculating the upright crop with reversed dimensions.
- Provides independent Photo Orientation and Video Orientation settings, each with Portrait, Landscape and Auto choices.
- Raises versionCode to 3 so the APK upgrades an installed build 2 using the same signing key.

## Build 2

- Uses a recording-relative monotonic EGL presentation clock instead of camera sensor timestamps, with increasing presentation times shared by composite and raw video outputs.
- Starts `MediaRecorder` before attaching encoder surfaces and detaches them synchronously before stopping the recorder.
- Defaults to MP4/H.264 Main, 1080p at 30 fps and 12 Mbps, with AAC at 48 kHz and 128 kbps. HEVC choices remain available.
- Adds Portrait, Landscape and Auto recording orientation. Landscape uses physical 1920 × 1080 encoder dimensions; the UI is locked during recording, and camera crops and PiP dimensions follow the canvas orientation.
- Changes the application label and ID, and raises the version to 1.0.1, allowing installation beside the original.
- Adds a reproducible ARM64 build script and FFprobe/FFmpeg recording validator.

The original MIT license and attribution remain in `LICENSE` and the source tree. Physical-device recording and Samsung Editor import still require validation on the Galaxy S20 FE.
