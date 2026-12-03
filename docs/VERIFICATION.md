# Verification report

## OpenSSL host

On macOS arm64 with OpenSSL 3.6.2, both peers reported TLS 1.3 and TLS_AES_256_GCM_SHA384 on the classical, hybrid and optional ML-DSA leaf endpoints. OpenSSL independently observed X25519 on 8443, X25519MLKEM768 on 8444 and X25519MLKEM768 with an ML-DSA-65 handshake signature on 8445. All three authenticated against the disposable public CA with IP verification. The server rejected an incompatible group and TLS 1.2, and the client rejected an absent trust anchor and a mismatched IP. An unsupported path returned HTTP 404. See [check_tls.py](../scripts/check_tls.py).

## Cryptographic vectors

The core suite covers all 16 registered algorithms on JDK 17. There are separate known-answer cases for ML-KEM-768 encapsulation and decapsulation, and valid/invalid verification vectors for ML-DSA-65 and SLH-DSA-SHA2-128f. The [fixture directory](../core/src/test/resources/acvp) records test groups and IDs.

## Android and benchmarks

- JDK 17 build completed with 23 core JVM and 2 Android JVM tests. Android lint completed without errors. Debug APK, instrumented APK and minified release AAB were built locally. The runtime SBOM is CycloneDX.
- Seven instrumented checks completed on an arm64 Android 17 / API 37 emulator. They exercised registry operations and tamper checks, Android Keystore ECDSA, aggregate export, the Compose ML-KEM flow, list persistence on recreation and scoped TLS diagnostics.
- The API 37.2 system image (build 16296984) negotiated X25519MLKEM768 with both Android TLS and BCJSSE against the same local server. An earlier Android 17 image rejected the platform hybrid handshake. The optional ML-DSA leaf completed on the host OpenSSL client. The Android BCJSSE attempt against the optional leaf did not complete.
- In the UI, importing the disposable public CA and comparing handshakes produced the [authenticated hybrid report](../assets/hybrid-en.png). The Spanish checklist retained a checked item after a force-stop and relaunch.
- The [ML-KEM-768 JSON](evidence/mlkem768-api37.json) was exported by the app on API 37 after three warmups and twenty measured samples. Median/p95 in milliseconds: key generation **2.152 / 4.125**, encapsulation **1.869 / 3.451**, decapsulation **2.518 / 5.029**. These measurements describe this emulator run. The report verified matching 32-byte secrets and implicit rejection, with a 1,184-byte public key, a 2,400-byte expanded private key and a 1,088-byte encapsulation.

Local checks establish behavior on these emulator and host environments. Physical-device performance, hardware-backed attestation, manual TalkBack and store distribution are separate validation work.
