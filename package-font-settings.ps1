param(
  # Emoji packs are no longer shipped, so the old "lite" split is gone: one
  # package now covers both former editions.
  [Parameter(Mandatory = $false)]
  [ValidateSet("full")]
  [string]$Edition = "full"
)

$ErrorActionPreference = "Stop"
$workspace = Split-Path -Parent $PSCommandPath
$moduleDir = Join-Path $workspace "font-settings"
$propPath = Join-Path $moduleDir "module.prop"

# A UTF-8 BOM in module.prop makes the installer read the module id as
# "<BOM>font-settings": KernelSU then ends up with two module directories whose
# list keys collide (the manager crashes) and customize.sh writes into the BOM
# directory, so uploaded fonts are silently lost. Refuse to ship that.
$propBytes = [System.IO.File]::ReadAllBytes($propPath)
if ($propBytes.Length -ge 3 -and $propBytes[0] -eq 0xEF -and $propBytes[1] -eq 0xBB -and $propBytes[2] -eq 0xBF) {
  throw "module.prop starts with a UTF-8 BOM; rewrite it as UTF-8 without BOM before packaging."
}

$version = ((Get-Content -LiteralPath $propPath | Where-Object { $_ -like "version=v*" }) -replace "^version=", "")
$suffix = ""
$archive = Join-Path $workspace ("font-settings_{0}{1}_KSU.zip" -f $version, $suffix)
$staging = Join-Path $env:TEMP ("font-settings-{0}-{1}" -f $version, $Edition)

if (Test-Path -LiteralPath $staging) {
  Remove-Item -LiteralPath $staging -Recurse -Force
}

Copy-Item -LiteralPath $moduleDir -Destination $staging -Recurse

# Bundle the built APK. It lives outside the module tree so the repository only
# holds sources; build it first (android/gradlew assembleRelease) or the package
# simply ships without the companion app.
$apk = Join-Path $workspace "android\app\build\outputs\apk\release\app-release.apk"
if (Test-Path -LiteralPath $apk) {
  $appDir = Join-Path $staging "app"
  New-Item -ItemType Directory -Force -Path $appDir | Out-Null
  Copy-Item -LiteralPath $apk -Destination (Join-Path $appDir "FontSettings.apk")
  Write-Output "  + app/FontSettings.apk"
} else {
  Write-Warning "app-release.apk not found; packaging without the companion app."
}

if (Test-Path -LiteralPath $archive) {
  Remove-Item -LiteralPath $archive -Force
}
tar -a -c -f $archive -C $staging *
Remove-Item -LiteralPath $staging -Recurse -Force
Write-Output $archive
