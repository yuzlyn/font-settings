# Font Settings for Android

Build with JDK 17, Android SDK 37 and the included wrapper. Keep `font-settings/` next to `android/`. Gradle bundles the font core as `assets/font-settings.zip` and checks the version against `module.prop`. The distribution consists of one APK. Never bundle the APK inside the core.

## Signing

Keep the original signing identity for subsequent releases. The default private directory is `~/.local/share/font-settings-signing/` on the Gradle host. Override it with `FONT_SETTINGS_SIGNING_DIR` when using a different build host. It must contain `release.p12` (PKCS12, alias `font-settings`) and `password` (a single line). Back up the keystore and its password securely, separately from the APK and source tree. Do not commit either file.

For an external keystore, set `FONT_SETTINGS_KEYSTORE`, `FONT_SETTINGS_KEY_ALIAS`, `FONT_SETTINGS_STORE_PASSWORD` and `FONT_SETTINGS_KEY_PASSWORD` through a private build environment. These settings take priority. Without a configured signing key the direct Gradle build uses a debug signature for local testing. The PowerShell distribution script requires a signing key unless explicitly invoked with `-TestBuild`.

From the repository root on Windows, run `./package-font-settings.ps1`. For a Windows build against the signing directory in WSL, set the path first in PowerShell, replacing the distribution name if needed.

```powershell
$env:FONT_SETTINGS_SIGNING_DIR = (wsl.exe wslpath -w /home/yuzlyn/.local/share/font-settings-signing).Trim()
./package-font-settings.ps1
```

On Linux, build and test from the repository root.

```sh
(cd android && bash gradlew :app:assembleRelease)
node tests/font-isolation-test.cjs
node tests/android-font-prepare-test.cjs
TMPDIR=/tmp sh tests/fontconfig-test.sh
python3 tests/single-apk-test.py android/app/build/outputs/apk/release/app-release.apk
```

Verify the signing certificate with `apksigner verify --verbose --print-certs` before distribution. The v3.0.0 release certificate SHA-256 is `cc0e215ec9d44ee6ca35feda7da0f6bcb0ff65cfdf09f49bccf900736c26223d`.

## Device behavior

`FontModel` serializes operations. `RootShell` provides bounded output, a timeout and a binary stdin pipe. `Module` probes the active and staged core, checks the embedded archive digest after transfer and invokes the detected manager. Editing is unavailable while a core is staged. Reboot remains a separate confirmed action. An old core can run its original services until restarted.

`tests/single-apk-test.py` uses temporary directories, fixture ROMs and simulated manager commands. It checks the packaged payload, migration, integrity checks, slot ordering and upload handling. It does not reboot or modify a phone. To verify a device installation, compare its pre-upgrade and staged lists, reboot manually when safe, then inspect the active version and font diagnostics.

### 獨立診斷版

在 `android` 目錄執行 `bash gradlew -PfontDiagnostics :app:assembleRelease`。使用相同簽章設定，輸出到相同的 release 目錄，請分開保存兩個 APK。診斷版的套件名稱為 `io.github.yuzlyn.fontsettings.diagnostics`，使用專用入口及唯讀腳本，沒有內建核心。詳見[日誌提交說明](../FONT-DIAGNOSTICS.md)。
