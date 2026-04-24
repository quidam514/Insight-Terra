export RELEASE_STORE_FILE=/absolute/path/to/release.jks && \
export RELEASE_STORE_PASSWORD='<set-secure-password>' && \
export RELEASE_KEY_ALIAS='<set-key-alias>' && \
export RELEASE_KEY_PASSWORD='<set-secure-password>' && \
./gradlew --no-daemon --stacktrace --info \
  -PallowEmbeddedPackStoreReleaseFallback=true \
  :app:assembleRelease
