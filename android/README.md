# Font Settings App

A thin Android front-end for the `font-settings` KernelSU module. The module still
does the systemless font mounting; this app only replaces the KernelSU manager's
WebUI host with a standalone APK:

- loads the **installed module's own WebUI** (so the UI always matches the
  module version),
- prefers the module's loopback WebUI server (`http://127.0.0.1:7125`), which
  already executes as root, so the app itself needs **no su grant**,
- falls back to a root-copied `file://` bundle plus a `window.ksu.exec` bridge
  when that server is unavailable,
- provides the system file picker for `.ttf` selection.

> This is the "option C" shape: the module is still required. It does **not**
> mount fonts by itself, so it cannot replace the module.

## Why a module is still needed

System font replacement happens before `system_server` starts: `/system/fonts/*`
and `/system/etc/fonts*.xml` must be overlaid at boot. KernelSU's module
mechanism already does that reliably (and handles OTA, SELinux and namespace
details). Doing the same from an app would need a boot-time script and a custom
mount layer, which is a different project ("option A").

## How it works

1. `MainActivity` probes `http://127.0.0.1:7125/index.html`. When the module's
   `service.sh` server answers, the page is loaded straight from it: the WebUI
   detects the HTTP transport on its own and every write goes through the
   module's root CGI. No su prompt, and the rendering is identical to a browser.
2. Otherwise it runs `su -c id`. If root is missing it shows a retry dialog.
3. It looks for `webroot/index.html` in
   `/data/adb/modules_update/font-settings` (pending update) or
   `/data/adb/modules/font-settings` (active), with the legacy
   `font_setting_coloros16` id as a fallback.
4. It copies that `webroot/` into the app cache via root, `chown`s it to the app
   uid and runs `restorecon`, then loads `file://…/index.html`.
5. `RootBridge` implements `window.ksu.exec(command, optionsJson, callbackName)`:
   each call runs `su -c <command>` on a worker thread and invokes the JS
   callback with `(exitCode, stdout, stderr)`.
6. `WebChromeClient.onShowFileChooser` forwards the WebUI's `<input type=file>`
   to the system picker.

Merged stdout/stderr is capped at 8 MB so a runaway command cannot blow up the
WebView bridge; the WebUI's own `base64` path-import is far below that in normal
use (the picker flow streams 80 KB chunks instead).

## Build

Requirements: JDK 17, Android SDK with platform 37 and build-tools 37.

```sh
cd android
# local.properties must point at your SDK:
#   sdk.dir=/path/to/Android/Sdk
gradle :app:assembleDebug     # debug build
gradle :app:assembleRelease   # currently signed with the debug key
```

The project intentionally has **no AndroidX/Kotlin dependencies**, so it builds
offline against the platform SDK alone.

## Release signing

`app/build.gradle` currently signs `release` with the debug keystore so the APK
is installable. Replace `signingConfig signingConfigs.debug` with a private
keystore before publishing; never ship the debug key.

## Compatibility

- `minSdk 26`, `targetSdk 37` (Android 8.0 – Android 17).
- Works with the v2.3.x and v2.5.x WebUI: both use the same
  `window.ksu.exec(command, options, callback)` contract.
- The module must be installed and enabled; the app only manages it.

## Security notes

- The JS bridge executes arbitrary `su` commands. The page is loaded from the
  installed module's own `webroot`, so only a trusted module can drive it. Do
  not point the loader at user-writable locations.
- No network permission is requested and no remote content is loaded.

## License

GPL-3.0, same as the rest of this repository. See `../LICENSE`.
