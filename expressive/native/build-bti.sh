#!/usr/bin/env bash
set -euo pipefail
root=$(pwd)
src=/work/chromium/src
export PATH="$src/third_party/rust-toolchain/bin:$src/third_party/llvm-build/Release+Asserts/bin:/usr/bin:/bin"
export CARGO_TARGET_DIR=/work/crlabs-rust
export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-Zbranch-protection=bti -C relocation-model=pic"
export CFLAGS_aarch64_linux_android="-mbranch-protection=bti"
export CC_aarch64_linux_android=clang
export AR_aarch64_linux_android=llvm-ar
d="$CARGO_TARGET_DIR/aarch64-linux-android/release"
cargo build --manifest-path "$root/expressive/native/engine/Cargo.toml" --locked --target aarch64-linux-android --release -j 6 -Zbuild-std=std,panic_abort
cd "$d"
ld.lld -r --gc-sections -u crlabs_should_block -u dromite_compile -u dromite_offsets libcrlabs_filter.a -o engine.o
llvm-objcopy --keep-global-symbol=crlabs_should_block --keep-global-symbol=dromite_compile --keep-global-symbol=dromite_offsets --strip-debug engine.o crlabs.o
llvm-readelf -n crlabs.o | grep BTI
ld.lld -shared -z force-bti --fatal-warnings crlabs.o -o check.so
llvm-ar rcs libcrlabs.a crlabs.o
cp libcrlabs.a "$root/.local/android-no-eyeo/"
cp libcrlabs.a "$src/chrome/renderer/"
