# Build one self-contained Android APK. Keep signing credentials outside git.
param([switch]$TestBuild)
$ErrorActionPreference = 'Stop'
$signingDir = if ($env:FONT_SETTINGS_SIGNING_DIR) { $env:FONT_SETTINGS_SIGNING_DIR } else { Join-Path $HOME '.local/share/font-settings-signing' }
if (!$TestBuild -and !$env:FONT_SETTINGS_KEYSTORE -and !(Test-Path (Join-Path $signingDir 'release.p12'))) {
  throw 'Set the distribution signing variables in android/README.md or use -TestBuild for local testing.'
}
$version = ((Get-Content (Join-Path $PSScriptRoot 'font-settings/module.prop') | Where-Object { $_ -like 'version=*' }) -replace '^version=', '')
Push-Location (Join-Path $PSScriptRoot 'android')
try {
  & .\gradlew.bat :app:assembleRelease
  if ($LASTEXITCODE -ne 0) { throw 'APK build failed' }
  $suffix = if ($TestBuild) { '-test' } else { '' }
  $apk = Join-Path $PSScriptRoot "FontSettings-$version$suffix.apk"
  Copy-Item 'app/build/outputs/apk/release/app-release.apk' $apk -Force
  Get-FileHash $apk -Algorithm SHA256
} finally { Pop-Location }
