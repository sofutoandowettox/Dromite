#!/usr/bin/env bash
# Run from the Cromite root in the dedicated CrLabsAndroid distribution.
set -euo pipefail
export PATH=/work/depot_tools:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
export DEPOT_TOOLS_UPDATE=0 GIT_TERMINAL_PROMPT=0
export GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=http.version GIT_CONFIG_VALUE_0=HTTP/1.1
repo="$PWD"
queue="$repo/.local/android-no-eyeo"
rev=b75a5a95ea1a1b55bdbfd6d9f42d47be7507fb8b
cd /work/chromium
exec 9>/work/android.lock
flock -n 9 || exit 2
trap 'echo "Failed at line $LINENO, exit $?"' ERR
test -s "$queue/cromite_patches_list.txt"
test -f .gclient
check_space() {
  local free
  free=$(df --output=avail -k /mnt/c | tail -1)
  if ((free < 45*1024*1024)); then echo 'Less than 45 GiB free on Windows'; return 1; fi
}
echo 'Waiting for Chromium checkout'
while ! test -s src/chrome/VERSION || ! git -C src rev-parse --verify HEAD >/dev/null 2>&1; do
  if ! pgrep -f '^git .*fetch .*b75a5a95' >/dev/null && ! pgrep -f '^git .*checkout .*FETCH_HEAD' >/dev/null; then
    echo 'Check /work/chromium/checkout.log'
    exit 3
  fi
  sleep 10
done
test "$(git -C src rev-parse HEAD)" = "$rev"
git -C src remote get-url origin >/dev/null 2>&1 || git -C src remote add origin https://chromium.googlesource.com/chromium/src.git
check_space
if [[ ! -e /work/synced ]]; then
  echo 'Syncing Android dependencies'
  gclient sync --nohooks --no-history -j 4 --revision "src@$rev"
  touch /work/synced
fi
cd src
test -e /work/deps.ready
check_space
if [[ ! -e /work/hooks.ready ]]; then
  gclient runhooks
  touch /work/hooks.ready
fi
mkdir -p /work/applied
while IFS= read -r name; do
  patch="$queue/patches/$name"
  if [[ -e "/work/applied/$name" ]]; then
    sha256sum --check --status "/work/applied/$name"
    continue
  fi
  echo "Applying $name"
  git apply --whitespace=nowarn "$patch"
  sha256sum "$patch" > "/work/applied/$name"
done < "$queue/cromite_patches_list.txt"
test ! -d components/adblock
(cd "$repo" && bash expressive/native/build-bti.sh)
python3 "$repo/expressive/native/dromite.py"
python3 "$repo/expressive/native/apply-ui.py"
mkdir -p out/CrLabs
{
  echo 'target_os = "android"'
  echo 'target_cpu = "arm64"'
  echo '_target_build = "chrome_public_apk"'
  sed -e 's/org.cromite.cromite/org.dromite.browser/g' \
      -e 's/^symbol_level=1/symbol_level=0/' \
      -e 's/^blink_symbol_level=1/blink_symbol_level=0/' \
      -e 's/generate_linker_map = true/generate_linker_map = false/' \
      -e 's/chrome_pgo_phase = 2/chrome_pgo_phase = 0/' "$repo/build/cromite.gn_args"
  echo
  echo 'use_thin_lto = false'
  echo 'v8_symbol_level = 0'
  echo 'use_debug_fission = false'
} > out/CrLabs/args.gn
check_space
[[ -s /work/depot_tools/python3_bin_reldir.txt ]] || /work/depot_tools/ensure_bootstrap
gn gen out/CrLabs
autoninja -C out/CrLabs -j 4 chrome_public_apk
find out/CrLabs/apks -name '*.apk' -exec sha256sum {} +
