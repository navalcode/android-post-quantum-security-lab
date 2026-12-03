# Enterprise migration playbook

## 1. Inventory

For each dependency record the service, owner, client versions, data lifetime, confidentiality horizon, threat scenario, protocol, cipher suite, named group, certificate algorithm, signing key custody, expiry, provider and rotation procedure. Mark unknowns and capture evidence both sides of any proxy or API gateway. Prioritize data whose confidentiality must outlast the expected migration.

| Area | Responsible team | Evidence to collect |
| --- | --- | --- |
| Retrofit and OkHttp | Mobile | Underlying client, connection policy, fallbacks and supported Android versions. Retrofit describes REST; the HTTP/TLS client and endpoints implement transport. |
| Certificate pinning | Mobile and security | Owners, backup pins, expiry, chain rotation, offline recovery and break-glass tests. |
| Keystore, EncryptedSharedPreferences and encrypted databases | Mobile and platform | Current APIs and deprecations, data format, AES key custody and recovery, backed-up state, migration paths and hardware evidence per key. |
| HTTPS, VPN, SSH and API gateways | Platform and infrastructure | Termination points, supported key exchange groups, signatures, fleet versions, intermediates, latency and isolation boundaries. |
| OAuth 2.0, OpenID Connect and JWT | Identity and backend | Issuer and audience checks, signing algorithms, JWKS and rotation. Upgrade transport and token signatures as independent changes. |
| Certificates, APK/AAB and distribution | PKI and release | CA and leaf algorithms, expiry, signer rollover, platform verifier support and distribution provider policy. |

## 2. Pilot

Stand up a throwaway gateway with independently verified TLS groups, a scoped CA and no sensitive payloads. Compare classical and hybrid endpoints while holding certificate and cipher policy constant. Add a separate client/certificate compatibility test. Check latency, failure classes, proxy behavior, revocation and rollback across supported clients.

## 3. Deploy and retire

Document opt-in and minimum groups. Roll out to a representative cohort, monitor errors without collecting secrets, and make any fallback visible and time bound. Rehearse key and pin rotation. Record who decides when classical-only paths expire. Continue device support and signing checks independently.

Sources and platform distinctions are maintained in [Research](RESEARCH.md). Personal authentication and recovery practices are covered in the [English](DIGITAL-SECURITY.md) and [Spanish](DIGITAL-SECURITY.es.md) checklists.
