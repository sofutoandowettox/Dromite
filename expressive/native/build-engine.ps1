$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = (Resolve-Path "$PSScriptRoot/../..").Path
$bin = "$env:LOCALAPPDATA/Android/Sdk/ndk/28.2.13676358/toolchains/llvm/prebuilt/windows-x86_64/bin"
$env:CARGO_TARGET_DIR = "$root/.local/rust-build"
$env:PATH = "$bin;$env:PATH"
$env:CC_aarch64_linux_android = "aarch64-linux-android28-clang.cmd"
$env:AR_aarch64_linux_android = "llvm-ar"
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $env:CC_aarch64_linux_android
$d = "$env:CARGO_TARGET_DIR/aarch64-linux-android/release"
$manifest = "$PSScriptRoot/engine/Cargo.toml"
cargo test --manifest-path $manifest --locked -j 6
cargo build --manifest-path $manifest --locked --target aarch64-linux-android --release -j 6
# Hide the Rust runtime behind three explicit C ABI symbols before linking into Chromium.
ld.lld.exe -r --gc-sections -u crlabs_should_block -u dromite_compile -u dromite_offsets "$d/libcrlabs_filter.a" -o "$d/engine.o"
llvm-objcopy.exe --keep-global-symbol=crlabs_should_block --keep-global-symbol=dromite_compile --keep-global-symbol=dromite_offsets --strip-debug "$d/engine.o" "$d/crlabs.o"
llvm-ar.exe rcs "$d/libcrlabs.a" "$d/crlabs.o"
& "$bin/aarch64-linux-android28-clang.cmd" -shared '-Wl,--no-undefined' "$d/crlabs.o" -o "$d/libcheck.so" -lm -ldl -llog
llvm-nm.exe --extern-only --defined-only "$d/libcrlabs.a"
py -3 "$PSScriptRoot/prepare.py"
# The final BTI-enabled archive is built by build-bti.sh in WSL.
