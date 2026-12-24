# LibreFret

App de Android libre para practicar guitarra. Sin suscripciones, sin anuncios, sin cuentas y sin internet. El único permiso es el micrófono, opcional: se pide al usar el afinador o al responder con la guitarra, y lo que oye no se guarda ni sale del dispositivo.

*Free Android app to practise guitar: no subscriptions, ads, accounts or internet. The microphone is optional. The interface is in Spanish and English. English summary below.*

<img src="docs/screenshot.png" width="300" alt="Mástil y tablatura sincronizados"> <img src="docs/circle.png" width="300" alt="Círculo de quintas"> <img src="docs/chords.png" width="300" alt="Progresión de acordes sobre el mástil">

<img src="docs/tablet.png" width="900" alt="En tablet, con el mástil completo">

## Qué hace

- **Mástil interactivo**: 13 escalas en las 12 tónicas, con notas (C D E o Do Re Mi) o intervalos. Toca un traste para oírlo.
- **Posiciones CAGED** o de **tres notas por cuerda**, o el mástil completo.
- **Tablatura sincronizada** con el mástil, con compás de entrada, metrónomo, bucle y de 40 a 240 BPM.
- **Ejercicios generados** para cualquier escala: subir y bajar, grupos de 3 y de 4, saltando notas, ligados, salto de cuerdas y frases al azar.
- **Acelerar**: suma BPM en cada vuelta del bucle, y guarda tu récord de cada escala y ejercicio.
- **Círculo de quintas** giratorio, con los acordes del tono, sus grados y la tonalidad relativa.
- **Progresiones** con batería para improvisar encima: el mástil resalta las notas del acorde que suena.
- **Biblioteca de acordes**: 16 tipos en todas las tónicas, con diagramas calculados para cada afinación.
- **Sesiones guiadas** de 35 o 15 minutos: ritmo, técnica, tono, diapasón, oído y repertorio por turnos, con un objetivo para cada bloque y el tiempo dedicado a cada pilar.
- **Entrenamiento**: encontrar notas en el mástil (en pantalla o con tu guitarra), intervalos de oído, racha y minutos de práctica.
- **Afinador**, siete afinaciones y modo para zurdos.
- **Metrónomo** a pantalla completa, de 2 a 6 tiempos por compás, que aprende el tempo si lo marcas tocando.
- **Tablets**: en horizontal y en vertical, con el mástil completo a la vista si cabe.
- **Sonido sintetizado** en el móvil (Karplus-Strong), sin grabaciones.

## Descargar / Download

APK en [Releases](https://github.com/jmsalazardev/librefret/releases/latest), para Android 8 o posterior. Al abrirlo, Android pide permiso para instalar apps de ese origen.

*Get the APK from [Releases](https://github.com/jmsalazardev/librefret/releases/latest) (Android 8 or later).*

## Compilar

Con Android Studio, o con el SDK de Android 36 instalado:

    ./gradlew assembleDebug
    ./gradlew testDebugUnitTest

El código está en `app/src/main/java/org/librefret/app`:

| Carpeta | Contenido |
|---|---|
| `music` | Teoría: escalas, afinaciones, posiciones, acordes, progresiones y ejercicios. Sin código de Android. |
| `audio` | Síntesis de cuerda y batería, secuenciador, salida de audio, micrófono y detección de tono. |
| `training` | Sesiones guiadas, juegos de notas y de oído, y progreso. |
| `ui` | Interfaz con Jetpack Compose. |

Para añadir una escala: una línea en `Scale` (`music/Theory.kt`) y su nombre en `strings.xml`.

## English

Interactive fretboard (13 scales, 12 keys, CAGED and three-notes-per-string positions, 7 tunings, left-handed mode), synchronized tab with metronome, loop and automatic speed-up, generated exercises, circle of fifths, chord library, backing progressions with drums, guided practice sessions, note and ear training, a tuner, a metronome with tap tempo, and a layout for tablets. Build with `./gradlew assembleDebug` (Android SDK 36).

## Licencia / License

[GPL-3.0-or-later](LICENSE)
