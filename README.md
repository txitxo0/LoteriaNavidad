# Lotería Tracker

App Android (Kotlin + Jetpack Compose) que vigila en segundo plano la Lotería de Navidad y El Niño con los resultados publicados por RTVE mediante la API JSON comunitaria NumerosLoteriaNavidad.

## Qué hace

- **Números**: añade número, euros jugados, personas con las que lo compartes (y cuánto pone cada una), quién guarda el décimo y el grupo al que pertenece (amigos, familia, etc.). Puedes filtrar la lista por grupo y ordenar por número o terminación. Al añadir un décimo, puedes elegir una foto o usar la cámara para sugerir el número con OCR local; siempre debes confirmar la lectura antes de guardarlo.
- **Resumen**: estado del sorteo, balance propio, cuentas por persona (te deben / les debes) y números premiados. Botón para compartir por WhatsApp.
- **Vigilancia**: servicio en primer plano que consulta cada cinco minutos, de acuerdo con la frecuencia de publicación de la fuente. Antes del sorteo solo pregunta el estado; al empezar comprueba tus números. Se para solo al terminar.
- **Notificaciones**: premio en uno de tus números (y de nuevo si sube de importe) y aviso del Gordo aunque no lo tengas.
- **Arranque automático**: alarma 5 minutos antes (22 dic 09:00 y 6 ene 12:00, hora de Madrid). Si Android no permite alarmas exactas, se programa una inexacta que puede retrasarse. Si Android impide arrancar el servicio, avisa con una notificación para abrir la app y pulsar «Iniciar vigilancia».
- **Ajustes**: retención de Hacienda (20 % sobre lo que pase de 40.000 € por décimo), respaldo JSON y botón para comprobar la conexión con la fuente.
- **Privacidad del OCR**: el reconocimiento de texto se realiza en el dispositivo con el modelo latino de ML Kit incluido en la app. Las imágenes no se envían a ningún servicio. La cámara solo pide permiso al usarla; las fotos se eligen con el selector del sistema, sin acceso general a la galería.
- **Retrocompatibilidad**: los grupos se añaden a los datos existentes como campos opcionales. Un respaldo creado antes de esta versión puede importarse sin perder los décimos anteriores; los boletos antiguos quedan sin grupo.

## Compilar sin Android Studio (GitHub Actions)

- **CI** (`.github/workflows/ci.yml`): en cada push a `main` y en cada PR ejecuta los tests y compila el APK de depuración (descargable como artefacto del workflow).
- **Release** (`.github/workflows/release.yml`): al subir una etiqueta `v*` compila el APK de release y crea la release en GitHub con el APK adjunto.

```bash
git tag v1.0.0
git push origin v1.0.0
```

El nombre de versión sale de la etiqueta (`v1.0.0` → `1.0.0`) y el código de versión del número de ejecución.

### Firma (recomendado)

Sin keystore, el APK se firma con una clave de depuración que **cambia en cada ejecución**: se puede instalar, pero no se actualiza encima de otra versión. Para firmar siempre con la misma clave:

```bash
keytool -genkeypair -v -keystore release.jks -alias loteria \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks   # (en macOS: base64 -i release.jks)
```

En el repo, *Settings → Secrets and variables → Actions*, crea:

| Secreto | Valor |
|---|---|
| `KEYSTORE_BASE64` | salida del `base64` anterior |
| `KEYSTORE_PASSWORD` | contraseña del keystore |
| `KEY_ALIAS` | `loteria` (o el alias que hayas usado) |
| `KEY_PASSWORD` | contraseña de la clave |

Guarda `release.jks` en un sitio seguro (el `.gitignore` ya lo excluye): si lo pierdes, no podrás publicar actualizaciones instalables sobre las anteriores.

## Compilar en local

Abre la carpeta en Android Studio (JDK 17); generará el wrapper de Gradle. O, con Gradle 8.9 instalado: `gradle assembleDebug`. Tests: `gradle testDebugUnitTest`.

## Notas

- La app usa los ficheros `CurrentStatus.json` para conocer el estado de la temporada y descarga el listado completo de premios cuando hay resultados. La fuente expresa importes por serie; la app los divide entre diez para mostrar el premio por décimo de 20 €.
- Los resultados se extraen de RTVE y los publica el proyecto comunitario [NumerosLoteriaNavidad](https://github.com/pclemente/NumerosLoteriaNavidad), con actualizaciones programadas cada cinco minutos durante el sorteo. Su disponibilidad y exactitud no están garantizadas; los resultados pueden ser provisionales y deben contrastarse con la lista oficial de SELAE.
- Los `CurrentStatus.json` publicados por la fuente identifican la temporada actual. Los listados y resúmenes históricos pueden corresponder al sorteo anterior y no se usan como resultados si el estado indica que el sorteo aún no ha comenzado.
- Fechas de los sorteos: `Modelos.kt` (enum `Sorteo`).
