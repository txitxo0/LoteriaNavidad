# Lotería Tracker

App Android (Kotlin + Jetpack Compose) que vigila en segundo plano la Lotería de Navidad y El Niño con la API de El País.

## Qué hace

- **Números**: añade número, euros jugados, personas con las que lo compartes (y cuánto pone cada una) y quién guarda el décimo.
- **Resumen**: estado del sorteo, balance propio, cuentas por persona (te deben / les debes) y números premiados. Botón para compartir por WhatsApp.
- **Vigilancia**: servicio en primer plano que consulta cada minuto. Antes del sorteo solo pregunta el estado (1 petición/min); al empezar comprueba tus números. Se para solo al terminar.
- **Notificaciones**: premio en uno de tus números (y de nuevo si sube de importe) y aviso del Gordo aunque no lo tengas.
- **Arranque automático**: alarma 5 minutos antes (22 dic 09:00 y 6 ene 12:00, hora de Madrid). Si Android no permite alarmas exactas, se programa una inexacta que puede retrasarse. Si Android impide arrancar el servicio, avisa con una notificación para abrir la app y pulsar «Iniciar vigilancia».
- **Ajustes**: retención de Hacienda (20 % sobre lo que pase de 40.000 € por décimo), respaldo JSON, botón «Probar la API» con la respuesta cruda.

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

- La API devuelve el premio por décimo de 20 €; la app lo escala según lo que juegas.
- Fechas de los sorteos: `Modelos.kt` (enum `Sorteo`).
- El País pide avisar si se hacen muchas peticiones: https://api.elpais.com/formularios/apis.pl
