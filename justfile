release_apk := "app/build/outputs/apk/foss/release/app-foss-release-unsigned.apk"

# Build an optimized FOSS release and sign it locally for testing.
release:
    env --unset=TABSLITE_KEYSTORE_FILE ./gradlew :app:assembleFossRelease
    "$(find -L "$ANDROID_HOME/build-tools" -name apksigner -type f | sort --version-sort --reverse | head --lines=1)" sign --ks .android/debug.keystore --ks-pass pass:android --key-pass pass:android "{{release_apk}}"

# Install the last locally signed release into Waydroid and wait until Android has replaced the app.
install:
    #!/usr/bin/env bash
    set -euo pipefail
    apps="${XDG_DATA_HOME:-$HOME/.local/share}/waydroid/data/app"
    old=$(echo "$apps"/*/com.gbros.tabslite-*)
    # Android installs asynchronously after `waydroid app install` returns, which refreezes a frozen container mid-install.
    busctl --system call id.waydro.Container /ContainerManager id.waydro.ContainerManager Unfreeze
    waydroid app install "{{justfile_directory()}}/{{release_apk}}"
    # Each install moves the app to a new code directory and deletes the old one when done.
    for _ in $(seq 120); do
        new=$(echo "$apps"/*/com.gbros.tabslite-*)
        if [[ -d $new && $new != "$old" ]]; then exit 0; fi
        sleep 0.5
    done
    echo "Timed out waiting for Waydroid to install com.gbros.tabslite" >&2
    exit 1

# Launch Tabs Lite and thaw the Waydroid container.
launch:
    waydroid app launch com.gbros.tabslite

# Remove build outputs and the APK left by the previous recipe.
clean:
    ./gradlew clean
    rm --force .tmp/tabslite-foss-release.apk

# Build, install and launch the current checkout in Waydroid.
run: release install
    waydroid app launch com.gbros.tabslite
