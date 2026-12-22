# Cat source runtime

Public runtime: https://github.com/fogtape/nodejs-mobile/releases/tag/v24.22.1-0

Asset: `nodejs-mobile-android-24.22.1-0.zip` (full ICU flavor).
SHA256: `d6fd9f610fe5d81fede8f0d400c5a62723247725a19831835f15abf4f0604250`.
This upstream mobile release is marked prerelease. It is being evaluated
in a test build, not claimed as device-validated production support.
The runtime license and bundled dependency notices are included in
`app/src/main/assets/licenses/Node-LICENSE.txt`.

Build the JNI bridge against this asset's `include/node` and ARM64
`libnode.so`, using NDK 27.2.12479018, C++20 and Android API 24.
The shared library uses 16KB load alignment. The runtime's C++ imports
were checked against the packaged `libc++_shared.so`; the C ABI finalizer
symbols are supplied by Android libc.

The source URL's MD5 document is treated as a checksum, not a TVBox JSON
configuration. Its companion JS file is downloaded, verified, and loaded
in a separate private Android process with loopback-only binding.
This checksum detects corruption or changed content, not source authenticity.
Only video sites below `/spider/` are imported. POST requests bridge the
home, category, detail, search and play endpoints to CatTV's Spider API.
Runtime-backed configuration is not restored from a stale cached port.

Unvalidated: device startup, native process death/rebinding, third-party
login/verification callbacks, arbitrary Cat bundles with different exports,
and long-duration playback. The included implementation supports a bundle
exporting `start()` and `/config` plus the CatVod POST endpoint contract;
it is not a claim of universal JS compatibility.
