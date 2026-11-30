#!/usr/bin/env bash
set -euo pipefail

test "$(uname -m)" = aarch64
sdk_root="${ANDROID_HOME:-/tmp/dualcam-sdk}"
sudo apt-get update
sudo apt-get install -y openjdk-17-jdk-headless qemu-user-static \
    libc6-amd64-cross libstdc++6-amd64-cross unzip zip curl openssl
mkdir -p "$sdk_root/cmdline-tools" /tmp/dualcam-x86/lib64 /tmp/dualcam-x86/lib
if [[ ! -x "$sdk_root/cmdline-tools/latest/bin/sdkmanager" ]]; then
    curl -fL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip \
        -o /tmp/dualcam-commandline.zip
    unzip -q /tmp/dualcam-commandline.zip -d "$sdk_root/cmdline-tools"
    mv "$sdk_root/cmdline-tools/cmdline-tools" "$sdk_root/cmdline-tools/latest"
fi
yes | "$sdk_root/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$sdk_root" --licenses >/dev/null || true
"$sdk_root/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$sdk_root" \
    'platforms;android-35' 'build-tools;35.0.0'
ln -sfn /usr/x86_64-linux-gnu/lib64/ld-linux-x86-64.so.2 \
    /tmp/dualcam-x86/lib64/ld-linux-x86-64.so.2
ln -sfn /usr/x86_64-linux-gnu/lib /tmp/dualcam-x86/lib/x86_64-linux-gnu
QEMU_LD_PREFIX=/tmp/dualcam-x86 "$sdk_root/build-tools/35.0.0/aapt2" version

sudo mkdir -p /opt/dualcam/keys /opt/dualcam/output
sudo chown -R "$(id -un):$(id -gn)" /opt/dualcam
if [[ ! -f /opt/dualcam/keys/dualcam-enhanced.jks ]]; then
    umask 077
    DUALCAM_PASSWORD="$(openssl rand -hex 24)"
    export DUALCAM_PASSWORD
    printf '%s\n' "$DUALCAM_PASSWORD" > /opt/dualcam/keys/password
    cp /opt/dualcam/keys/password /opt/dualcam/keys/password-key
    keytool -genkeypair -keystore /opt/dualcam/keys/dualcam-enhanced.jks \
        -alias dualcam-enhanced -keyalg RSA -keysize 3072 -validity 10000 \
        -dname 'CN=DualCam Enhanced' -storepass:env DUALCAM_PASSWORD \
        -keypass:env DUALCAM_PASSWORD -noprompt
fi
chmod 600 /opt/dualcam/keys/dualcam-enhanced.jks /opt/dualcam/keys/password*
