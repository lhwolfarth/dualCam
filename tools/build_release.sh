#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
sdk_root="${ANDROID_HOME:-/tmp/dualcam-sdk}"
gradle_home="${GRADLE_USER_HOME:-/tmp/dualcam-gradle}"
key_file="${DUALCAM_KEYSTORE:-/opt/dualcam/keys/dualcam-enhanced.jks}"
pass_file="${DUALCAM_KEY_PASSWORD_FILE:-/opt/dualcam/keys/password}"
key_pass_file="${DUALCAM_KEY_PASSWORD_FILE_SECOND:-/opt/dualcam/keys/password-key}"
output_file="${DUALCAM_OUTPUT:-/opt/dualcam/output/DualCam-Enhanced-1.0.1.apk}"

test -f "$key_file"
test -f "$pass_file"
test -f "$key_pass_file"
test -x "$sdk_root/build-tools/35.0.0/zipalign"
export ANDROID_HOME="$sdk_root" GRADLE_USER_HOME="$gradle_home"
export QEMU_LD_PREFIX="${QEMU_LD_PREFIX:-/tmp/dualcam-x86}"
cd "$repo_root/android"
./gradlew :app:assembleRelease --no-daemon
unsigned="$repo_root/android/app/build/outputs/apk/release/app-release-unsigned.apk"
test -f "$unsigned"
mkdir -p "$(dirname "$output_file")"
aligned="${output_file%.apk}.aligned.apk"
"$sdk_root/build-tools/35.0.0/zipalign" -f 4 "$unsigned" "$aligned"
"$sdk_root/build-tools/35.0.0/apksigner" sign \
    --ks "$key_file" --ks-key-alias dualcam-enhanced \
    --ks-pass "file:$pass_file" --key-pass "file:$key_pass_file" \
    --out "$output_file" "$aligned"
"$sdk_root/build-tools/35.0.0/apksigner" verify --verbose --print-certs "$output_file"
sha256sum "$output_file"
