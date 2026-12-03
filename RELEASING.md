# Releasing the Android SDK

## Version and credentials

Create a version-bump PR that sets `VERSION_NAME` in root `gradle.properties`, updates README installation examples and records release notes in CHANGELOG. The public publishing defaults otherwise retain the last published version, 2.0.36; never republish that immutable version. The root property sets both Maven and runtime SDK versions. An explicit `-PsdkVersion=<next-version>-SNAPSHOT` is available for development snapshots. Stale version fields in module-local properties are ignored.

Use Java 11, Android SDK platform 28, build tools 30.0.0 and the Gradle wrapper. Keep credentials only in ignored `affirm/gradle.properties`:

```properties
NEXUS_USERNAME=<Central-Portal-token-username>
NEXUS_PASSWORD=<Central-Portal-token-password>
signing.keyId=<last-eight-characters-of-key-ID>
signing.password=<GPG-passphrase>
signing.secretKeyRingFile=/absolute/path/to/secring.gpg
```

The token needs access to `com.affirm`; the signing key must be valid and publicly available on a supported keyserver. See [Central tokens](https://central.sonatype.org/publish/generate-portal-token/) and [signing requirements](https://central.sonatype.org/publish/requirements/gpg/).

## After the version PR is approved and merged

1. Check out its exact merged commit with a clean tracked tree. Run `./gradlew clean build :affirm:verifyReleaseMetadata --no-daemon --console=plain` and `python3 tools/test-publishing.py`. Verify the reported full coordinates and version against the version-bump PR.
2. Complete the merchant/device testing required for the flows being enabled. Passing builds do not prove a real identity-verification journey.
3. After publication approval, create the GitHub release/tag at that merged commit, using the full SDK version without a `v` prefix.
4. From the same machine and network connection, run sequentially:

```sh
./gradlew :affirm:uploadArchives --no-daemon --console=plain
./gradlew :affirm:uploadToPortal -Ppublishing_type=automatic --no-daemon --console=plain
```

The transfer requests automatic publication after validation; it does not prove publication finished. Omitting `publishing_type` leaves manual Portal control. See the [Sonatype staging API procedure](https://central.sonatype.org/publish/publish-portal-ossrh-staging-api/).

5. Confirm PUBLISHED in [Central Portal](https://central.sonatype.com/publishing), inspect the version directory under [Maven Central](https://repo1.maven.org/maven2/com/affirm/affirm-android-sdk/), then build a consumer against that published version.

Merging or creating a GitHub release does not upload Maven artifacts. After an upload error, inspect Portal/staging state before retrying; published versions are immutable.
