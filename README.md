![Android Post-Quantum Security Lab cover](assets/cover.png)

# Android Post-Quantum Security Lab

[Español](README.es.md) · [Download the APK](https://github.com/navalcode/android-post-quantum-security-lab/releases/latest) · [Research notes](docs/RESEARCH.md) · [Digital security checklist](docs/DIGITAL-SECURITY.md)

[![Verify and package](https://github.com/navalcode/android-post-quantum-security-lab/actions/workflows/verify.yml/badge.svg)](https://github.com/navalcode/android-post-quantum-security-lab/actions/workflows/verify.yml)

PQLab is an Android research lab for measuring classical and post-quantum primitives, inspecting HTTPS connections and testing cryptographic migration decisions. **Engineering for the quantum era.**

- **Run real operations.** Generate keys, encapsulate and decapsulate, sign and verify, encrypt and decrypt, or compute hashes and MACs. The app verifies the evidence and exercises altered inputs where relevant.
- **Measure operations independently.** Use a single run or a warmed benchmark. Inspect timings and encoding sizes, then export numeric results as JSON or CSV.
- **Compare TLS handshakes.** Observe a classical and a hybrid key exchange on separate ports, with the negotiated group reported by the authenticated local server. Public HTTPS inspection reports the fields exposed by the Android client.
- **Inspect the device.** Review JCA services, software-library support and the security level reported for a temporary P-256 Android Keystore key.
- **Learn and review.** Walk through the quantum threat model, plan a staged migration, and use an offline checklist inspired by Girish Gupta’s digital security article.

## Mobile Post-Quantum Security Lab

PQLab Android is part of **Mobile Post-Quantum Security Lab**. The SwiftUI client shares this OpenSSL backend. **Platform exchange** confirms an ephemeral ML-KEM-768 offer with AES-256-GCM and verifies ML-DSA-65 signatures in both directions. Report schema v2 adds platform and runtime metadata to JSON and CSV. [iOS client](https://github.com/navalcode/pqlab-ios) · [Shared contracts](https://github.com/navalcode/pqlab-ios/tree/main/shared) · [Reproducible tests](https://github.com/navalcode/pqlab-ios/blob/main/docs/INTEROPERABILITY.md)

## Emulator captures

<p>
<a href="assets/overview-en.png"><img width="195" alt="PQLab overview" src="assets/overview-en.png"></a>
<a href="assets/mlkem-en.png"><img width="195" alt="Verified ML-KEM result" src="assets/mlkem-en.png"></a>
<a href="assets/hybrid-en.png"><img width="195" alt="Authenticated hybrid TLS group" src="assets/hybrid-en.png"></a>
<a href="assets/checklist-es.png"><img width="195" alt="Digital security checklist in Spanish" src="assets/checklist-es.png"></a>
</p>

[Watch the emulator walkthrough](assets/walkthrough.mp4).

## Run

Open the repository root in an Android Studio version compatible with **AGP 9.3**. Install Android SDK Platform 37.1, Build-Tools 36.0.0, and JDK 17. The app declares API 26 as the minimum and targets API 36.

```bash
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open **Experiments**, select **ML-KEM-768** and tap **Run experiment**. The report shows a 1,184-byte public key, a 1,088-byte encapsulation, a matching 32-byte secret on both sides, and a different secret after ciphertext alteration. Try **ML-DSA-65** to verify a signature and reject the altered message. Select **Benchmark** for 3 warmups and 20 measured samples.

### Transport lab

```bash
cd server
PQLAB_PQ_CERT=1 docker compose up --build --detach
docker compose cp tls-lab:/run/pqlab/ca.pem ./pqlab-ca.pem
python3 ../scripts/check_tls.py --docker --ca /run/pqlab/ca.pem --pq-cert
docker compose down
```

Leave Compose running while testing Android. Copy **only** the public CA into emulator Downloads and import it in **TLS → Local transport lab**. Choose **10.0.2.2** on the standard emulator or **127.0.0.1** with both required ports forwarded using `adb reverse`. The two default ports accept only X25519 (8443) and X25519MLKEM768 (8444). The optional 8445 listener uses a leaf with an ML-DSA-65 public key and a classical CA signature. Its TLS client must support the ML-DSA certificate handshake. Local trust is scoped to the demo build and these endpoints. Choose Android TLS to observe platform behavior or explicitly choose BCJSSE to test an independent software provider.

## Architecture

```mermaid
flowchart LR
    UI[Compose screens] --> VM[ViewModel and StateFlow]
    VM --> Registry[Explicit algorithm selection]
    Registry --> JCA[Android JCA]
    Registry --> BC[Bouncy Castle lightweight API]
    VM --> Key[Android Keystore and KeyInfo]
    VM --> TLS[OkHttp and Android TLS]
    TLS --> Lab[OpenSSL TLS lab]
    VM --> Local[Checklist properties and requested file export]
```

Kotlin · Jetpack Compose and Material 3 · coroutines · StateFlow · Navigation Compose · Preferences DataStore · Bouncy Castle 1.87 · OkHttp 5.5.1 · OpenSSL 3.5+ · JUnit · GitHub Actions. Versions are pinned in the [version catalog](gradle/libs.versions.toml).

## Evidence and scope

Read the [verification report](docs/VERIFICATION.md) for environments, observed handshakes, and checks actually run. [Benchmark methodology](docs/BENCHMARKS.md) explains the timing boundaries and why sizes depend on representation. Runtimes, benchmark scores and TLS capabilities vary between devices and builds. The downloadable APK is a demo signed with a build-time debug certificate. PQLab is educational research software and carries no FIPS validation or app-store approval.

- [Algorithm inventory and provider boundaries](docs/RESEARCH.md)
- [Architecture and decisions](docs/ARCHITECTURE.md)
- [Threat model and reporting](SECURITY.md)
- [Enterprise migration guide](docs/MIGRATION.md)
- [Personal digital security checklist](docs/DIGITAL-SECURITY.md)
- [Contributing and roadmap](CONTRIBUTING.md)

A personal research project by [Manuel Naval](https://github.com/navalcode), developed with AI assistance. [Apache-2.0](LICENSE) for original project code. See [third-party notices](THIRD_PARTY.md) for libraries, tools and NIST fixtures.
