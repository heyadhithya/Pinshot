# Pinshot 1.2

An Android camera for documenting a site visit, creating a photo report and sharing only the files you choose. Android 10 or later. No account, ads, paid controls, analytics or server setup. MIT-licensed app code.

[**Download Pinshot 1.2 for Android**](https://raw.githubusercontent.com/heyadhithya/Pinshot/v1.2.0/downloads/Pinshot-1.2.apk) · [Releases](https://github.com/heyadhithya/Pinshot/releases) · [Report a bug](https://github.com/heyadhithya/Pinshot/issues/new)

### Install

Download the APK on Android 10 or newer and open it. If you already have a signed Pinshot 1.0 installation, install the update over it. Export private photos before changing devices or uninstalling. [Verify the SHA-256 checksum](SHA256SUMS).

The 1.2 build includes eight photo layouts, a private album and PDF reports. The photo renderer, location QR and PDF output were tested with synthetic inputs. Live camera and video compatibility still need confirmation on physical phones. Videos are unstamped.

<details><summary>Preview all eight stamps</summary>

![Eight stamp layouts using synthetic locations and sample maps](docs/templates.png)

</details>

## First visit

1. Grant camera access. Allow foreground location for GPS stamps. Wait for an accuracy estimate in metres. A stale or absent fix prompts you to wait or take a time-only photo.
2. Optional: enable the map icon for an OpenStreetMap street tile, place name, address and country flag when available. This sends location information outside the device. Tap **Edit address** to label a site manually within 100 m of the current fix for this session. Long-press the viewfinder to open a map link.
3. Open the folder beside the shutter to name the album, add a project, note, company, phone or reporting label. Pick a logo in Settings. Choose a template and review the live preview.
4. Press the yellow shutter. Photos stay in **Preview** until you export them to Pictures/Pinshot or share them. Swipe to browse. **Share** mode opens the system chooser after a shot. The email option adds a recipient and subject for compatible email clients. You choose the destination and confirm sending.
5. Tap **Reports**, choose 1–50 photos, add a title and remarks and select a PDF destination. Each image gets a page. For long reports, check available memory and storage. Review location details and any unstamped originals before sharing.

## Templates

| Template | Use |
| --- | --- |
| Universal | Date header, place, coordinates, time and available altitude |
| Time | Large clock with date and place |
| Brand | Company and optional custom logo |
| Scan Location | A local QR code for a Google Maps URL alongside the map or accuracy panel |
| Classic | Compact place and time with map or accuracy |
| Reporting | Editable check-in or check-out label |
| Compass | Approximate heading, direction, altitude and magnetic field where available |
| Advanced | Clock, map and available sensor readings |

Every layout can display a note, project, counter, Pinshot mark and front/rear indicator. Text may be shortened. A map tile requires both a recent fix and a successful fetch. Map-free layouts use the address when available. Without a fix no location QR is created. Scanning via Settings is separate from adding a QR stamp. Detected text is displayed locally and never opened automatically.

## Camera and settings

- Switch camera, flash, viewfinder grid, centre autofocus, zoom and selectable tap and volume controls. Hardware support varies. The viewfinder is portrait and may crop the camera edges. Automatic orientation rotates the output before stamping. Portrait and landscape-left locks are available.
- Three JPEG presets target widths of 1280, 2048 and 3264 before rotation. Pinshot picks a nearby supported camera size and limits working memory. **Keep original JPEG** stores another private file under the job's Originals group with the source JPEG image data and an updated EXIF orientation tag. It may retain camera metadata. Export it separately if needed.
- **Video** records a plain MP4 directly to Movies/Pinshot after confirmation. Choose SD, HD or Full HD. An unsupported profile falls back to device low quality. Audio is optional. Tap the square to stop. Leaving the camera also stops recording. Video has no burned-in stamp and is outside the private photo album.
- Dark, light and system menu themes. The viewfinder and album stay dark for contrast. English and partial Hindi localization. Some dialogs, help and both bundled video guides are in English.
- Private star feedback opens an email draft. Share app sends the APK through Android's chooser. There is no store listing or public rating service in this build.

## Privacy and limits

Uninstalling or clearing app data removes private files. Export important photos first. Gallery exports, videos and destination folders may be backed up by other apps. Deleting a private photo does not delete copies already shared or exported. A stamp exposes whatever you see, including coordinates encoded in a QR. Review originals for device metadata. No background location tracking. Photos are not uploaded by Pinshot.

Locations can be inaccurate or simulated. A fix may be up to 60 seconds old. The device's network clock is used where available on Android 13+, with device time as fallback. Stamps are editable and are unsuitable as authenticated proof of presence.

Online maps are off initially. Enabling them requests public tiles near the fix, caches tiles locally and invokes Android geocoding, which can disclose coordinates to a provider. Opening a location link shares it with the selected handler. Map data and tiles © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Review the [tile policy](https://operations.osmfoundation.org/policies/tiles/) and configure an appropriate provider before high-volume distribution. This version has no satellite imagery.

## Build from source on Linux

Install a JDK 17, Android SDK platform 35, Build Tools 35.0.0, platform-tools and zip. Set ANDROID_HOME to the SDK root. The included libraries and videos make an offline build possible after setup.

~~~sh
export PATH="$ANDROID_HOME/build-tools/35.0.0:$ANDROID_HOME/platform-tools:$PATH"
./build.sh
adb install -r out/Pinshot.apk
~~~

The script creates a local development key inside out/. Keep that directory private. Use separate release signing for production. A new local key cannot update an existing installation signed by a different key. Never uninstall without exporting private photos. ECJ and PLATFORM can select a compiler JAR and android.jar. To regenerate optional video guides run python3 tutorials.py with FFmpeg, libx264, drawtext and DejaVu fonts installed.

## Test on an isolated emulator

~~~sh
mkdir -p out/geo
javac -d out/geo Geo.java tests/GeoTest.java
java -ea -cp out/geo com.framilton.pinshot.GeoTest
./test-build.sh
adb install -r -g out/Pinshot.apk
adb install -r out/test.apk
runner=com.framilton.pinshot.check/com.framilton.pinshot.Check
adb shell am instrument -w "$runner"
adb shell am instrument -w -e capture yes "$runner"
adb shell am instrument -w -e ui yes "$runner"
adb shell am instrument -w -e video yes "$runner"
~~~

Require result code -1 and the expected PASS markers. The first test generates synthetic photos and checks QR decoding, orientations, unmarked copies, a two-page PDF and provider restrictions. The capture test injects a synthetic fix, double taps and expects one new private image. The UI test emits base64 JPEGs. Use a clean emulator and synthetic camera only. The capture test leaves its photo in the emulator album.

Before release on real phones, test permissions and denial, both cameras, four rotations, autofocus, magnetic calibration, GPS loss, network failure, QR scans, video with and without audio, gallery export, recipient handling and large reports. Verify the orientation of each exported image and the contents of a scanned location.

## Contributions and licensing

Open a focused change with the Android version, reproducible steps, expected result and a regression test. Remove personal locations, photos, credentials and signing files from contributions.

Pinshot code is MIT licensed. Project Nayuki's QR encoder is vendored under MIT. ZXing core 3.5.3 is bundled under Apache 2.0 for QR detection, with a SHA-256 check in build.sh. See lib/ and the source notices. App licensing does not cover third-party map data.
