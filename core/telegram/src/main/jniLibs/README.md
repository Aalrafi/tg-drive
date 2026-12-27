# TDLib native libraries

`libtdjni.so` is required at runtime and is not committed (about 30 MB per ABI).

Place the stripped libraries here:

```
core/telegram/src/main/jniLibs/arm64-v8a/libtdjni.so
core/telegram/src/main/jniLibs/armeabi-v7a/libtdjni.so
core/telegram/src/main/jniLibs/x86_64/libtdjni.so
```

Build them with:

```
./scripts/build-tdlib-android.sh
```

Pinned versions, commits, and original SHA-256 values are in `core/telegram/TDLIB_PROVENANCE.md`.
