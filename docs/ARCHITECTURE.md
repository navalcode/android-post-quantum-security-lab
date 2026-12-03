# Architecture and decisions

## 001 · Separate measurements from Android

`core` is a Kotlin/JVM module. It defines operations, outcomes, aggregate timing and a registry. JCA adapters cover the classical experiments. The Bouncy Castle adapter uses the lightweight classes directly, preserving the existing global JCA provider order. Platform capability lookup is reported separately. `app` owns Compose, navigation, Android Keystore, OkHttp, storage access and the benchmark export. A single ViewModel composes the services and exposes immutable StateFlow snapshots. Manual composition keeps the injection graph small and easy to replace in tests.

## 002 · Make algorithm policy explicit

The registry maps an exact algorithm ID to its capability and adapter. The caller chooses a policy and algorithm before running. `POST_QUANTUM_ONLY` rejects classical selections. An unavailable service is surfaced instead of switching algorithms. KEM, signature, symmetric encryption, hash, key management and capability discovery use distinct contracts. A production system would additionally version its wire formats, persist the policy with the data owner, and define minimum algorithms and tested rollback per service.

## 003 · Observe multiple TLS properties independently

OkHttp uses a new, bounded Android TLS client per action. Public HTTPS uses system trust and ordinary hostname validation. No redirects, retries, credentials or application tokens are used. Standard sessions expose version, cipher and peer chain. The app reports an unavailable negotiated group on public connections rather than fabricating one.

The debug local path accepts one user-selected, valid self-signed CA in memory. Its independent trust manager is created per call and used only on fixed loopback hosts and lab ports, with ordinary hostname checks and without proxies. The operator explicitly chooses Android TLS or a private BCJSSE provider instance. Failed handshakes never switch providers. The public trust manager remains the system default. Server diagnostics come from the same authenticated connection that the app displays. On the backend each listener enforces one group with TLS 1.3. `SSL_get_negotiated_group` is read after the handshake. An independent OpenSSL client checks the value and verifies certificate and hostname.

## 004 · Split experiment data from local progress

Crypto keys and results stay in memory. The app exports only public aggregate metadata and obtains the destination through Android’s document picker. Recovery checklist storage holds stable item IDs in Preferences DataStore. It carries no account or credential data and performs no audit of device security settings. App backup is disabled so checklist state is local to the installation.

## 005 · Allow reproducible distribution

A version catalog, Gradle wrapper checksum and artifact verification cover the Android dependency graph. GitHub Actions verifies JVM and emulator behavior, lint, formatting, secrets and the Docker server, then packages an APK and a CycloneDX Android runtime SBOM. The default release build is minified and unsigned. The tagged demo distribution uses the build’s debug signature and includes checksums. Apache-2.0 covers original material in this repository.
