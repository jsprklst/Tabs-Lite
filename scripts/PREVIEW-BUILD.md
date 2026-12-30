# Fast Android preview builds

The normal upstream CI is unchanged. The separate preview workflow runs exclusively
on pushes to `preview/apk` in the owner's fork. Do not push this branch until
a new build has been explicitly approved.

## Signing

A dedicated RSA 3072-bit Android signing key was created on 30 December 2026 for build 5.
The public SHA-256 fingerprint is recorded in `scripts/preview-cert.sha256`.
Never commit or upload the private keystore or password to GitHub. Keep the owner’s private recovery backup out of the repository. GitHub API access for
provisioning repository secrets was unavailable, so signing is performed locally
after downloading the GitHub Actions build artifact. The dedicated keystore
and password are stored in the restricted directory
`$HOME/.local/share/tabs-lite-preview-signing` in the signing environment, outside
the Git checkout. Do not regenerate the key. If the signing environment changes,
restore the existing key and password from a secure backup before signing.
A verified private recovery backup exists. Restore precisely the build 5 key from that backup if the local signing directory is missing. Do not generate another key.

The first APK signed with the new key cannot update the old runner-signed APK
in place. Preserve any user data first; uninstall the old APK, then install
the new one. Subsequent previews using the same key can update in place.

## Approved preview

Push the desired source snapshot to `preview/apk` once an APK is requested.
The workflow builds only FOSS Debug for Android, runs Android host and FOSS
unit tests, reuses Gradle caches, and uploads the intermediate debug APK and
the official Android SDK apksigner JAR. Download and extract the artifact from
the trusted workflow. Run locally:

```bash
bash scripts/sign-preview-apk.sh app-foss-debug.apk apksigner.jar Tabs-Lite-Chord-Shapes.apk
```

This re-signs the APK, verifies its signature and compares the sole signer's
digest with the pinned public fingerprint. Only deliver the verified output.
Never deliver the intermediate runner-signed APK. The workflow does not run
desktop/iOS builds or publish a release. The normal PR workflow remains available
for full validation. Do not use the preview branch for the PR.
