#!/bin/bash
# Prepares a GitHub Linux runner: KVM, an emulator shaped like a Samsung Galaxy M32 5G (720x1600, 320 dpi, Android 13).
# setup.sh <api level> [width height dpi]
set -e
API=${1:-33}; W=${2:-720}; H=${3:-1600}; DPI=${4:-320}
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm; sleep 1
sudo chmod 666 /dev/kvm || true
(sudo apt-get update -qq && sudo apt-get install -y -qq libpulse0 libxkbcommon0 ffmpeg) > /dev/null 2>&1 || true
pip install -q numpy pillow uiautomator2 2>&1 | tail -1
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
IMG="system-images;android-$API;google_apis;x86_64"
yes 2>/dev/null | sdkmanager --licenses > /dev/null 2>&1 || true
sdkmanager --install emulator platform-tools "$IMG" > /tmp/sdk.log 2>&1 || (tail -5 /tmp/sdk.log; exit 1)
echo no | avdmanager create avd --force -n lab -k "$IMG" > /dev/null 2>&1
CFG=$(find ~/.android ~/.config -name config.ini -path '*lab.avd*' 2>/dev/null | head -1)
sed -i -E '/^(hw.lcd|hw.ramSize|hw.keyboard|disk.dataPartition|hw.camera|vm.heapSize)/d' "$CFG"
cat >> "$CFG" <<C
hw.lcd.width=$W
hw.lcd.height=$H
hw.lcd.density=$DPI
hw.ramSize=4096
vm.heapSize=256
hw.keyboard=no
disk.dataPartition.size=4G
C
echo "emulator $(emulator -version | head -1)"; echo "$CFG"
