#!/bin/bash
# Usage: ANDROID_HOME=... ANDROID_AVD_HOME=... tools/emulator.sh <avd name>
# TCG = processor in software: works in a cloud container without /dev/kvm, start takes many minutes.
[ -e /dev/kvm ] && ACC=on || { ACC=off; export ANDROID_I_WANT_MY_TCG=yes; }
exec "$ANDROID_HOME/emulator/emulator" -avd "$1" -no-window -no-audio -no-boot-anim -no-snapshot -accel $ACC -gpu swiftshader_indirect -no-metrics -memory 4096 ${HTTPS_PROXY:+-http-proxy "$HTTPS_PROXY"}
