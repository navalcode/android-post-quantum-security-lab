# Security policy and threat model

## Scope

PQLab runs on a developer-controlled device or emulator and uses synthetic data. The local OpenSSL server is a diagnostic fixture intended for loopback. The app performs a single ordinary HTTPS request on an origin selected by the user. It sends no account credentials or authentication tokens and does not follow redirects.

| Risk | Control and remaining exposure |
| --- | --- |
| Untrusted network, CA substitution and redirects | HTTPS hostname verification and the system trust store for public origins. The debug path adds only the user-selected lab root to its own client, only for the fixed local addresses and ports. Choosing the correct public CA remains the operator’s responsibility. |
| Incorrect claims about quantum security | Group evidence comes from authenticated local server diagnostics, checked independently on the server test path. Public HTTPS reports unavailable group. Certificate, transport, Keystore protection and APK signing are separate evidence. |
| Secret or identifier leakage | Synthetic data, transient key material, no result logs containing key bytes, no analytics and an aggregate export. Intended writes are the requested document and the local checklist progress. Runs and JVM memory can still retain transient copies managed by libraries. |
| Lab PKI compromise | A new one-day CA per server run. Encrypted transient PEM keys and restricted passphrase files live in a permission-limited tmpfs in Docker. The CA private key is removed after issuance. An attacker with access to the live process or private workspace can still access that run’s credentials. |
| Policy downgrades | Exact registry selection. TLS listeners enforce one group and TLS 1.3. An unsupported client fails without a silent retry against another endpoint. |
| Distribution integrity | Pinned Gradle artifacts, pinned workflow actions, a secret scan and a runtime SBOM. The demo APK is debug-signed. Educational code and example PKI are unsuitable for production data. |

Use [GitHub private vulnerability reporting](https://github.com/navalcode/android-post-quantum-security-lab/security/advisories/new) for security issues. Include affected versions and a concise reproduction using synthetic inputs. Avoid posting private keys, credentials, personal data or production endpoints. Public GitHub issues are appropriate for ordinary defects and documentation.
