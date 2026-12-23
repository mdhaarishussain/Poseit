#!/bin/bash
# setup.sh <api level> [width height dpi] [image]: prepares a GitHub Linux runner with an emulator shaped like a
# Samsung Galaxy M32 5G (720 x 1600, 320 dpi).
set -e
API=${1:-33}; W=${2:-720}; H=${3:-1600}; DPI=${4:-320}; KIND=${5:-google_apis}
. "$(dirname "$0")/env.sh"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm; sleep 1
sudo chmod 666 /dev/kvm
which ffmpeg > /dev/null || (sudo apt-get update -qq && sudo apt-get install -y -qq ffmpeg) > /dev/null 2>&1
pip install -q --break-system-packages pillow==13.0.0 uiautomator2==3.15.2
IMG="system-images;android-$API;$KIND;x86_64"
yes 2>/dev/null | timeout 60 sdkmanager --licenses > /dev/null 2>&1 || true
for try in 1 2 3; do  # a download that breaks off ("Premature EOF") works the next time
  timeout 300 sdkmanager --install emulator platform-tools "$IMG" > /tmp/sdk.log 2>&1 && break
  tail -c 300 /tmp/sdk.log; [ $try = 3 ] && exit 1
done
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd --force -n lab -k "$IMG" > /tmp/avd.log 2>&1 || { cat /tmp/avd.log; exit 1; }
CFG=$ANDROID_AVD_HOME/lab.avd/config.ini
sed -i -E '/^(hw.lcd|hw.ramSize|hw.keyboard|hw.mainKeys|disk.dataPartition|hw.camera|vm.heapSize)/d' "$CFG"
cat >> "$CFG" <<C
hw.lcd.width=$W
hw.lcd.height=$H
hw.lcd.density=$DPI
hw.ramSize=4096
vm.heapSize=256
hw.keyboard=no
hw.mainKeys=no
hw.camera.back=emulated
hw.camera.front=emulated
disk.dataPartition.size=4G
C
echo "phone ready: API $API, ${W}x$H at $DPI dpi, $(emulator -version 2>/dev/null | head -1)"
