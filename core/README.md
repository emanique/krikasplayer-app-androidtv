# The core of the app

The Rust core that keeps the account, the library and the add-ons, with its Kotlin bridge.

The compiled libraries are in `stremio-core-kotlin/src/androidMain/jniLibs/`. They only change with this folder: `./gradlew compileNativeLibs` builds them again (needs Rust and the Android NDK).

[Licences and credits](../THIRD-PARTY.md).
