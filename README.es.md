![Portada de Android Post-Quantum Security Lab](assets/cover.png)

# Android Post-Quantum Security Lab

[English](README.md) · [Descargar APK](https://github.com/navalcode/android-post-quantum-security-lab/releases/latest) · [Investigación técnica](docs/RESEARCH.md) · [Lista de seguridad digital](docs/DIGITAL-SECURITY.es.md)

PQLab es un laboratorio Android para medir primitivas clásicas y poscuánticas, inspeccionar conexiones HTTPS y ensayar decisiones de migración criptográfica. **Engineering for the quantum era.**

- **Ejecuta operaciones reales.** Genera claves, encapsula y desencapsula, firma y verifica, cifra y descifra, o calcula resúmenes y MAC. La app comprueba los resultados y prueba entradas alteradas cuando corresponde.
- **Mide las operaciones por separado.** Haz una prueba única o una medición con calentamiento. Consulta tiempos y tamaños por codificación y exporta los resultados a JSON o CSV.
- **Compara handshakes TLS.** Observa un intercambio clásico y uno híbrido en puertos separados. El servidor local autenticado declara qué grupo ha negociado. El analizador público muestra los campos expuestos por el cliente Android.
- **Inspecciona el dispositivo.** Consulta servicios JCA, algoritmos de la biblioteca externa y el nivel de seguridad que declara Android Keystore para una clave P-256 temporal.
- **Aprende y revisa.** Recorre el modelo de amenaza cuántica, planifica una migración por fases y usa la lista sin conexión inspirada en el artículo de Girish Gupta.

## Mobile Post-Quantum Security Lab

PQLab Android forma parte de **Mobile Post-Quantum Security Lab**. iOS tiene su propia aplicación nativa SwiftUI y comparte este backend OpenSSL. El módulo **Intercambio entre plataformas** confirma una oferta efímera ML-KEM-768 mediante AES-256-GCM y verifica firmas ML-DSA-65 en las dos direcciones. El esquema v2 registra la plataforma y el entorno en los informes JSON y CSV. [Cliente iOS](https://github.com/navalcode/pqlab-ios/blob/main/README.es.md) · [Contratos](https://github.com/navalcode/pqlab-ios/tree/main/shared) · [Pruebas reproducibles](https://github.com/navalcode/pqlab-ios/blob/main/docs/INTEROPERABILITY.md)

## Capturas del emulador

<p>
<a href="assets/overview-en.png"><img width="195" alt="Inicio de PQLab" src="assets/overview-en.png"></a>
<a href="assets/mlkem-en.png"><img width="195" alt="Resultado ML-KEM verificado" src="assets/mlkem-en.png"></a>
<a href="assets/hybrid-en.png"><img width="195" alt="Grupo TLS híbrido autenticado" src="assets/hybrid-en.png"></a>
<a href="assets/checklist-es.png"><img width="195" alt="Lista de seguridad digital en español" src="assets/checklist-es.png"></a>
</p>

[Ver el recorrido en el emulador](assets/walkthrough.mp4).

## Ejecutar

Abre la raíz en una versión de Android Studio compatible con **AGP 9.3**. Instala Android SDK Platform 37.1, Build-Tools 36.0.0 y JDK 17. La app declara API 26 como mínimo y API 36 como objetivo.

```bash
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Abre **Pruebas**, selecciona **ML-KEM-768** y pulsa **Ejecutar experimento**. Verás una clave pública de 1.184 bytes, un encapsulado de 1.088 bytes, un secreto coincidente de 32 bytes y otro secreto tras alterar el texto encapsulado. Prueba **ML-DSA-65** para verificar una firma y rechazar un mensaje alterado. **Medición** ejecuta 3 rondas de calentamiento y 20 muestras.

### Laboratorio de transporte

```bash
cd server
PQLAB_PQ_CERT=1 docker compose up --build --detach
docker compose cp tls-lab:/run/pqlab/ca.pem ./pqlab-ca.pem
python3 ../scripts/check_tls.py --docker --ca /run/pqlab/ca.pem --pq-cert
docker compose down
```

Mantén Compose en marcha mientras pruebas Android. Copia **solo** la CA pública a Descargas del emulador e impórtala en **TLS → Laboratorio de transporte local**. Selecciona **10.0.2.2** en el emulador estándar o **127.0.0.1** tras redirigir los puertos necesarios con `adb reverse`. Los puertos principales aceptan únicamente X25519 (8443) y X25519MLKEM768 (8444). El puerto opcional 8445 usa un certificado con clave pública ML-DSA-65 firmado por una CA clásica. Requiere que el cliente TLS pueda validar la autenticación ML-DSA. La confianza local queda acotada a la compilación de demostración y a esos destinos. Elige TLS de Android para observar la plataforma o selecciona explícitamente BCJSSE para probar un proveedor software independiente.

## Arquitectura

```mermaid
flowchart LR
    UI[Pantallas Compose] --> VM[ViewModel y StateFlow]
    VM --> Registry[Selección explícita de algoritmo]
    Registry --> JCA[JCA de Android]
    Registry --> BC[API ligera de Bouncy Castle]
    VM --> Key[Android Keystore y KeyInfo]
    VM --> TLS[OkHttp y TLS de Android]
    TLS --> Lab[Laboratorio TLS de OpenSSL]
    VM --> Local[Marcas de la lista y exportación de archivo]
```

Kotlin · Jetpack Compose y Material 3 · coroutines · StateFlow · Navigation Compose · Preferences DataStore · Bouncy Castle 1.87 · OkHttp 5.5.1 · OpenSSL 3.5+ · JUnit · GitHub Actions. Versiones fijadas en el [catálogo](gradle/libs.versions.toml).

## Evidencia y alcance

El [informe de verificación](docs/VERIFICATION.md) recoge entornos, negociaciones observadas y pruebas realizadas. La [metodología](docs/BENCHMARKS.md) explica qué se cronometra y cómo afecta la representación a los tamaños. Los tiempos y las funciones TLS dependen del dispositivo y la compilación. El APK descargable se firma con un certificado de depuración generado en la compilación. PQLab es un laboratorio educativo y carece de validación FIPS o aprobación en tiendas.

- [Inventario y límites de los proveedores](docs/RESEARCH.md)
- [Arquitectura y decisiones](docs/ARCHITECTURE.md)
- [Modelo de amenazas y comunicación de fallos](SECURITY.md)
- [Guía de migración empresarial](docs/MIGRATION.md)
- [Lista de seguridad digital personal](docs/DIGITAL-SECURITY.es.md)
- [Contribuciones y hoja de ruta](CONTRIBUTING.md)

Proyecto personal de [Manuel Naval](https://github.com/navalcode), desarrollado con asistencia de IA. Código original bajo [Apache-2.0](LICENSE). Los [avisos de terceros](THIRD_PARTY.md) cubren bibliotecas, herramientas y vectores NIST.
