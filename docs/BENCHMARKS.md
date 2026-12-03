# Benchmark methodology

- **Input.** The app uses a fixed synthetic message where applicable. KEM and key agreements do not consume that message. Each iteration generates fresh keys. The clock is monotonic. Duration includes the provider call and its immediate setup inside the timed block.
- **Samples.** Single runs contain one observation. Benchmarks discard three warmups and retain twenty samples per executed operation. The median interpolates the two center observations for an even count. The p95 is the nearest-rank observation. The UI shows ranges and a bar chart for the selected statistic.
- **Checks.** Correctness checks run alongside timing. Tamper verification and auxiliary key generation are outside timing blocks unless a phase explicitly labels the operation. CPU affinity, frequency, JIT compilation, garbage collection and thermal state are uncontrolled. Emulator numbers describe that run.
- **Sizes.** Bouncy Castle raw and expanded FIPS keys, JCA X.509/SPKI and PKCS #8 encodings, DER ECDSA signatures, and GCM ciphertext plus its authentication tag are labeled separately. Variable representations are from the final sampled iteration. A private-key size is an integer, and key bytes are never included in the report.
- **Comparison.** Compare like operations and record providers, security parameters, Android API, device type and build. An ML-KEM operation and AES encryption have different purposes. This app does not estimate heap or power use.
- **Export.** JSON contains versioned timing and size records. CSV contains one row per timing, size or check. Timings use integer nanoseconds. Both exports include the Android API, algorithm, provider and sample settings. Neither includes secrets, payloads, origin names or device model.

The [verification report](VERIFICATION.md) records measured environments and observations. To reproduce a run, clear other workloads, note the build and platform, repeat the same experiment and compare the distributions.
