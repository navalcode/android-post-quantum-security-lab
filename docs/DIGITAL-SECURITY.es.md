# Lista de seguridad digital en la era de la IA

[English](DIGITAL-SECURITY.md)

Esta guía adapta los temas prácticos de [A digital security checklist for the AI age](https://girishgupta.com/beyond-the-parrot/20260810-digital-security-checklist-for-the-age-of-ai/), de Girish Gupta. Abre **Guía → Lista de control** para marcar las prácticas que hayas revisado. PQLab solo guarda las marcas en el dispositivo. Cada marca registra tu revisión manual y carece de valor como comprobación técnica de otro sistema.

| Revisión | Qué hacer |
| --- | --- |
| Correo y recuperación | Empieza por la cuenta que permite restablecer las demás. Revisa direcciones, teléfonos y preguntas de recuperación. Si es compatible, registra una llave física de respaldo y prueba la recuperación antes de retirar una vía. Una dirección separada puede ayudarte a controlar la exposición en servicios críticos. |
| Contraseñas y filtraciones | Usa un gestor y genera una contraseña única por cuenta. Sustituye primero las reutilizadas en cuentas importantes. Usa contraseñas largas y distintas para las que debas memorizar. Si consultas filtraciones, valora si te conviene compartir la dirección con ese servicio. |
| Inicio de sesión resistente al phishing | Prioriza las passkeys o llaves físicas compatibles, que vinculan la autenticación al servicio. Los códigos de una app de autenticación todavía pueden reenviarse desde páginas de phishing. Conserva códigos de recuperación en un lugar accesible de forma independiente. |
| Número móvil | Pregunta por la protección de portabilidad y el PIN de cuenta de tu operadora. Revisa qué servicios dependen de recuperar por SMS antes de cambiar de número o retirar opciones. |
| Dispositivos | Instala actualizaciones, activa el cifrado y el bloqueo, deshabilita la compartición y el acceso remoto innecesarios y revisa cómo responder a una pérdida. En iPhone, consulta la protección en caso de robo si tu dispositivo es compatible. Una VPN desplaza parte de la visibilidad al proveedor y deja vigentes los riesgos de phishing y recuperación. |
| Copias de seguridad | Automatiza copias cifradas, mantén una copia independiente y restaura un archivo de prueba. Verifica que podrías obtener las claves y las instrucciones si pierdes el dispositivo principal. |
| Suplantación e IA | Confirma peticiones inesperadas de pagos, credenciales o recuperación desde un número conocido u otro canal. Acordad cómo devolver una llamada urgente en familia. Una voz, una imagen o un mensaje convincente resulta insuficiente por sí solo. |
| Pagos | Consulta con tu entidad las tarjetas virtuales, los límites y los avisos disponibles. Comprueba cargos inesperados por el canal oficial de la entidad. Mantén fuera del laboratorio cualquier dato de tarjeta o recuperación. |
| Protección de la identidad | Consulta las fuentes oficiales de tu jurisdicción. Los bloqueos de crédito de EE. UU. y otras medidas dependen de las entidades y normas locales. |

## Cómo se aplican estas prácticas en PQLab

- **Descargas.** Usa la [página de releases](https://github.com/navalcode/android-post-quantum-security-lab/releases/latest). Compara el APK con `SHA256SUMS` de la misma release. El checksum detecta discrepancias con ese manifiesto. La confianza en el repositorio y en el origen de la release sigue siendo necesaria. `apksigner verify --print-certs pqlab-demo.apk` muestra el certificado de firma Android. La firma de depuración aporta integridad del artefacto y carece de una prueba de identidad independiente.
- **Datos mínimos.** La app no usa cuentas y la lista funciona sin conexión. El análisis HTTPS se ejecuta al solicitarlo. Las exportaciones contienen tiempos agregados, tamaños y comprobaciones. Conserva el material privado de la CA en el servidor e importa en la demo solo el certificado público.
- **Revisión antes de ejecutar.** Lee los archivos de shell y Python. El script de auditoría de Mac pertenece al artículo original y queda fuera de lo que ejecuta PQLab.
- **Higiene del repositorio.** Revisa el segundo factor, la recuperación y el acceso a releases. La verificación de dependencias, el escaneo y el SBOM ayudan a revisar código y paquetes. Comprueba que puedes recuperar las releases, los materiales de recuperación y la documentación.

[Artículo original de Gupta](https://girishgupta.com/beyond-the-parrot/20260810-digital-security-checklist-for-the-age-of-ai/) · [Guía NIST de autenticadores](https://csrc.nist.gov/pubs/sp/800/63/b/4/final) · [Passkeys de Android](https://developer.android.com/identity/passkeys) · [CISA sobre copias y recuperación](https://www.cisa.gov/stopransomware/ransomware-guide) · [Protección en caso de robo de Apple](https://support.apple.com/es-es/120340) · [Protección de crédito en EE. UU.](https://www.usa.gov/credit-freeze) · [INCIBE sobre ingeniería social](https://www.incibe.es/ciudadania/tematicas/ingenieria-social)
