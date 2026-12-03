# Third-party notices

| Component | Origin and license |
| --- | --- |
| Bouncy Castle Java 1.87 | [Bouncy Castle](https://www.bouncycastle.org/download/bouncy-castle-java/), [MIT notice](docs/licenses/BouncyCastle-MIT.md) extracted from the distributed JAR. |
| JDK and Android platform APIs | Platform dependencies. The APK uses Android-provided interfaces and providers for JCA and Keystore. |
| AndroidX, Android Gradle Plugin, Kotlin, coroutines, OkHttp and AndroidX Test | See the component origins and licenses in the release build’s CycloneDX SBOM and Gradle metadata. Primary libraries use Apache-2.0. |
| Gradle wrapper | Apache-2.0, [license](gradle/licenses/gradle-LICENSE.txt) and [notice](gradle/licenses/gradle-NOTICE.txt). |
| OpenSSL | [Apache-2.0 upstream notice](https://github.com/openssl/openssl/blob/openssl-3.5/LICENSE.txt). The separate container uses Alpine packages and their package licenses. The APK contains no OpenSSL binary from this lab server. |
| NIST ACVP | The [NIST ACVP Server repository](https://github.com/usnistgov/ACVP-Server/tree/c719d09ba78c58c8a2083f0967c23fafb2e088bc/gen-val/json-files), subject to its [preserved notice](docs/licenses/NIST-ACVP.txt). On 3 December 2026 selected published synthetic inputs and expected values were transcribed from JSON to Java properties. Cryptographic values are unchanged and identified by the original test group and ID. |
| Girish Gupta | Original article credited in the [English](docs/DIGITAL-SECURITY.md) and [Spanish](docs/DIGITAL-SECURITY.es.md) guides. The checklist is written for PQLab. |
