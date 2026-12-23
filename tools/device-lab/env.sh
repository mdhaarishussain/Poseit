# source env.sh: tools on the path, one place for the virtual phone, and adb calls that can't hang.
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
# avdmanager would otherwise write to ~/.config/.android/avd on GitHub's runners and the emulator look in ~/.android/avd.
export ANDROID_AVD_HOME=$HOME/.android/avd
export PACKAGE=com.poseit.app
LAB=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
a() { timeout "${T:-20}" adb "$@"; }
