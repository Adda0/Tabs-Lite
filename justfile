release_apk := "app/build/outputs/apk/foss/release/app-foss-release-unsigned.apk"

# Build an optimized FOSS release and sign it locally for testing.
release:
    env --unset=TABSLITE_KEYSTORE_FILE ./gradlew :app:assembleFossRelease
    "$(find -L "$ANDROID_HOME/build-tools" -name apksigner -type f | sort --version-sort --reverse | head --lines=1)" sign --ks .android/debug.keystore --ks-pass pass:android --key-pass pass:android "{{release_apk}}"

# Install the last locally signed release into Waydroid.
install:
    waydroid app install "{{justfile_directory()}}/{{release_apk}}"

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
