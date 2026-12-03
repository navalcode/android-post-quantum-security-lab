# Verification report

## OpenSSL host

On macOS arm64 with OpenSSL 3.6.2, both peers reported TLS 1.3 and TLS_AES_256_GCM_SHA384 on the classical, hybrid and optional ML-DSA leaf endpoints. OpenSSL independently observed X25519 on 8443, X25519MLKEM768 on 8444 and X25519MLKEM768 with an ML-DSA-65 handshake signature on 8445. All three authenticated against the disposable public CA with IP verification. The server rejected an incompatible group and TLS 1.2, and the client rejected an absent trust anchor and a mismatched IP. An unsupported path returned HTTP 404. See [check_tls.py](../scripts/check_tls.py).

## Cryptographic vectors

The core suite covers all 16 registered algorithms on JDK 17. There are separate known-answer cases for ML-KEM-768 encapsulation and decapsulation, and valid/invalid verification vectors for ML-DSA-65 and SLH-DSA-SHA2-128f. The [fixture directory](../core/src/test/resources/acvp) records test groups and IDs.
