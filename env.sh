# Local tool paths (not used in CI). Usage: . ./env.sh
T=$HOME/work/_tools
export JAVA_HOME=$T/jdk21 ANDROID_HOME=$T/android-sdk ANDROID_SDK_ROOT=$T/android-sdk
export PATH=$T/jdk21/bin:$T/android-sdk/platform-tools:$PATH
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true"
