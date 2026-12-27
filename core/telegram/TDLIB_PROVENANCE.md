# TDLib provenance

- TDLib: 1.8.72
- Official source commit: ba53e6aefe05047ca11c476bfad519c5d580e7d5
- OpenSSL: 3.5.10 LTS
- OpenSSL commit: 938b2b47eb2a7c2d12fd0f23aa14b560249883ca
- Android API level: 26
- ABIs: arm64-v8a, armeabi-v7a, x86_64
- STL: c++_static
- Build type: MinSizeRel (no LTO; full LTO exceeded local build memory)
- NDK: 28.2.13676358
- CMake: 3.31.6
- License: Boost Software License 1.0, see TDLIB_LICENSE_1_0.txt

## SHA-256

- arm64-v8a/libtdjni.so: f6d70fca996ae5864f5f3521d433156d16c220355b4b55a69e11b95ac9f5cf7e
- armeabi-v7a/libtdjni.so: e5752b23bbdc50ac05cb9ceaf5d49e776687b31261727847982c42fb1ae47e56
- x86_64/libtdjni.so: 6887b4b91d445da5e56e725075b1f57e11d6a5eee8e691490ab350ed849cbd3f
- Client.java: ea37f5c3f2cb894ad14381a22e1c6ca22affbaa25346669ff117e0b489e6eabe
- TdApi.java: 068402684348e952bb1a36caa7e843e218406741235a4d0542db4701dd3bef86

64-bit libraries were verified with 16 KB ELF LOAD alignment (0x4000).

## Native libraries are not in git

Each `libtdjni.so` is about 30 MB, which is over the web upload limit, so the
binaries are not committed. Rebuild them with the pinned versions above:

```
./scripts/build-tdlib-android.sh
```

That script writes:

- `core/telegram/src/main/jniLibs/arm64-v8a/libtdjni.so`
- `core/telegram/src/main/jniLibs/armeabi-v7a/libtdjni.so`
- `core/telegram/src/main/jniLibs/x86_64/libtdjni.so`

GitHub Actions workflow `.github/workflows/tdlib-android.yml` builds the same
libraries and uploads them as the `tdlib-1.8.72-android` artifact. After a
rebuild, compare SHA-256 values with the list above. A rebuild from this
script can differ from those original hashes because of host toolchain and
strip differences; the original hashes remain the reference for the 1.0.8
binaries. A later GitHub Release asset is the intended long-term download
path if CI artifacts expire.
