$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = (Resolve-Path "$PSScriptRoot/../..").Path
Push-Location $root
try {
    $out = '/work/chromium/src/out/CrLabs/apks'
    foreach ($ext in 'apk','apk.pathmap.txt','apk.mapping') {
        wsl.exe -d CrLabsAndroid -- cp "$out/ChromePublic.$ext" ".local/Dromite-017-ui.$ext"
        if ($LASTEXITCODE -ne 0) { throw 'Packaging failed before deployment' }
    }
    py -3 expressive/native/sign-local.py .local/Dromite-017-ui.apk Dromite-0.17-arm64.apk
    if ($LASTEXITCODE -ne 0) { throw 'Packaging failed before deployment' }
    py -3 expressive/native/check-ui.py
    if ($LASTEXITCODE -ne 0) { throw 'Packaging failed before deployment' }
    $apk = '.local/Dromite-0.17-arm64.apk'
    Get-FileHash $apk
    if (Test-Path -LiteralPath .local/dromite-target.sha256) {
        py -3 expressive/native/install-wireless.py $apk
        if ($LASTEXITCODE -ne 0) { throw 'Wireless update failed' }
    }
} finally {
    Pop-Location
}
