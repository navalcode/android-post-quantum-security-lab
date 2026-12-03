# Digital security checklist for the AI era

[Español](DIGITAL-SECURITY.es.md)

This guide adapts the practical topics in Girish Gupta’s [A digital security checklist for the AI age](https://girishgupta.com/beyond-the-parrot/20260810-digital-security-checklist-for-the-age-of-ai/). Open **Learn → Checklist** to mark what you’ve reviewed. PQLab stores only checkmarks on the device. Manual confirmation describes your review and gives no assurance about another system’s configuration.

| Review | What to do |
| --- | --- |
| Email and recovery | Start with the account that can reset your other logins. Review recoverable addresses, phone numbers and questions. Enroll a spare hardware key if supported and test recovery before removing any route. A dedicated address can help control exposure for critical services. |
| Passwords and breach exposure | Use a password manager and generated unique passwords. Replace reused credentials on important accounts first. Keep memorized passwords long and distinct. Use a reputable breach-notification service only when you are comfortable disclosing the address you query. |
| Stronger sign-in | Prefer passkeys or hardware security keys where supported. They bind authentication to the relying party. One-time authenticator codes can still be relayed by phishing sites. Use stronger recovery where possible and keep backup codes independently accessible. |
| Mobile number | Ask your carrier about porting protection and a separate account PIN. Review services that still use SMS for account recovery before changing phone numbers or removing recovery paths. |
| Devices | Install supported updates, enable encryption and screen lock, turn off unnecessary file sharing and remote access, and learn the lost-device controls. On compatible iPhones, review Stolen Device Protection. A VPN shifts some network visibility to the VPN operator and leaves phishing and account recovery concerns in place. |
| Backups | Automate encrypted backups, keep a separate copy and restore a test file. Verify that recovery keys and instructions are available when the primary device is lost. |
| Impersonation and AI | Confirm unexpected requests about payment, credentials or account recovery through a known number or separate channel. Prepare a family callback routine. A convincing voice, image or message is insufficient by itself. |
| Payments | Check supported virtual-card controls, limits and transaction alerts with your provider. Use the provider’s official contact channel if a charge is unexpected. Never share card or recovery details in the lab. |
| Identity protections | Use current government or consumer protection guidance for your jurisdiction. US credit freezes and other identity controls depend on local institutions and rules. |

## How PQLab applies the practices

- **Downloads.** Use the repository’s [release page](https://github.com/navalcode/android-post-quantum-security-lab/releases/latest). Compare the APK to `SHA256SUMS` from the same release. The checksum detects a mismatch with that manifest. Trust in the repository and release origin is still required. `apksigner verify --print-certs pqlab-demo.apk` shows the Android signing certificate. A debug certificate establishes artifact integrity and provides no independent identity assurance.
- **Minimal data.** The app has no accounts and the checklist has no network calls. HTTPS inspection occurs only when requested. Benchmark exports contain aggregate timings, sizes and checks. Keep CA private material inside the lab and import only the public CA into the demo session.
- **Review before execution.** Read the shell and Python files before running them. The original article’s Mac audit script belongs to the article and is outside this project’s executable workflow.
- **Repository hygiene.** Keep MFA recovery and release access under review. Dependency verification, scanning and SBOMs help audit code and dependencies. Test that you can retrieve releases, recovery materials and documentation before relying on them.

[Gupta’s original article](https://girishgupta.com/beyond-the-parrot/20260810-digital-security-checklist-for-the-age-of-ai/) · [NIST authenticator guidance](https://csrc.nist.gov/pubs/sp/800/63/b/4/final) · [Android passkeys](https://developer.android.com/identity/passkeys) · [CISA backup and recovery](https://www.cisa.gov/stopransomware/ransomware-guide) · [Apple Stolen Device Protection](https://support.apple.com/en-us/120340) · [US government credit freezes](https://www.usa.gov/credit-freeze) · [INCIBE social engineering](https://www.incibe.es/ciudadania/tematicas/ingenieria-social)
