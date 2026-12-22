# Dolby Vision RPU bridge

Source: https://github.com/quietvoid/dovi_tool

Pinned revision: `614c816b6446dcd1dbaf433403d499a6026fbb5a`.
Crate: `dolby_vision`, version `3.4.0`, MIT license (included).

The Android ARM64 binary uses Rust 1.88.0, NDK 27.2.12479018,
`aarch64-linux-android`, API 24, `capi`, `--cfg cargo_c`, panic abort,
and static Rust linkage. The local crate's `[lib]` section needs
`crate-type = ["staticlib", "rlib"]`.

Build the upstream crate with `cargo build --release --features capi
--target aarch64-linux-android --lib`, setting the target linker to the
NDK's `aarch64-linux-android24-clang`. Configure this CMake project with
the NDK toolchain, `ANDROID_ABI=arm64-v8a`, `ANDROID_PLATFORM=android-24`,
and `DOVI_LIBRARY` pointing at the resulting `libdolby_vision.a`.
Copy `libcattv_dovi.so` into `app/src/main/jniLibs/arm64-v8a`.

The bridge accepts a bounded HEVC RPU NAL unit without its start code.
It rejects non-Profile-7 metadata and uses upstream conversion mode 2.
All upstream allocations are freed on success and failure.
The first byte of upstream's `repr(C)` RpuDataHeader is its documented
`guessed_profile` field; this ABI is tied to the pinned revision.

The Media3 adapter preserves native Profile 7 playback when advertised
by the device. Conversion is conditional on native Profile 8 support,
unencrypted input, and a recognized Dolby Vision configuration record.
Profile 5 is never reinterpreted as HDR10.

Profile 7 conversion discards the enhancement layer. It preserves the
base-layer resolution and converts RPU metadata to Profile 8.1, but does
not reproduce the full FEL enhancement signal. Native playback remains
preferred. Android hardware playback and malformed native-input behavior
still require device validation.
