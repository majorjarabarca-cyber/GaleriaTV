# Galería TV — tu televisor Aiwa convertido en un cuadro

App para Android TV y Google TV que muestra tus obras de arte a pantalla completa y las cambia cada cierto tiempo. Lee las imágenes de la memoria de la TV o de una memoria USB.

## Qué hace

- Busca imágenes (JPG, PNG, WEBP, BMP, GIF, HEIC y AVIF; AVIF requiere Android 12 o superior) en la memoria de la TV y en todas las memorias USB conectadas.
- Puedes elegir mostrar todas las imágenes o solo una carpeta (por ejemplo `Cuadros`). Las subcarpetas se incluyen.
- Si existe una carpeta llamada **Cuadros**, **Arte**, **Obras**, **Pinturas** o **Galeria**, la app la elige sola la primera vez.
- Puedes cambiar de obra cada 10 s, 20 s, 30 s, 1, 2, 5, 10, 15 o 30 min, o cada 1 hora.
- El orden puede ser aleatorio o por nombre.
- Hay tres formas de presentar las obras:
  - **Galería**: con marco de madera, filete dorado y paspartú sobre una pared oscura.
  - **Ajustar**: la obra completa, con bordes negros.
  - **Llenar**: ocupa toda la pantalla y recorta los bordes.
- Las obras cambian con un fundido suave.
- Muestra el título, que sale del nombre del archivo (`Monet - Nenúfares.jpg` se ve como «Monet - Nenúfares»).
- La pantalla no se apaga ni entra en protector mientras la exposición está activa.
- Si conectas o sacas la memoria USB, la lista se actualiza sola.
- **Música de fondo:** toca los archivos de audio (MP3, M4A, AAC, OGG, FLAC, WAV) que estén en una carpeta llamada **Musica** (también sirve «Música» o «Music»), en la memoria USB o en la TV. La música sube de volumen suavemente, se repite en bucle y continúa donde quedó la vez anterior.
- Puedes hacer que la exposición empiece sola al abrir la app.

## Control remoto durante la exposición

| Botón | Acción |
|---|---|
| ◀ / ▶ (o CH− / CH+) | Obra anterior / siguiente |
| OK | Pausar o continuar las obras |
| Play/Pausa (o Silencio) | Pausar o continuar la música |
| Stop ■ | Siguiente pista de música |
| ▲ / ▼ / Info | Ver título, número de obra y carpeta |
| Atrás | Volver al menú |

## Cómo conseguir el APK

### Opción A: compilarlo en GitHub (sin instalar nada)
1. Crea una cuenta gratuita en github.com y un repositorio nuevo.
2. Sube todo el contenido de esta carpeta, incluida la carpeta oculta `.github`. Puedes usar el botón «Add file → Upload files».
3. Entra en la pestaña **Actions**. La compilación «Compilar APK» se ejecuta sola y tarda unos 5 minutos.
4. Cuando termine con ✅, abre la ejecución y descarga **GaleriaTV-apk**. Dentro está `app-debug.apk`.

### Opción B: Android Studio
1. Abre la carpeta `GaleriaTV` con Android Studio.
2. Espera a que termine de sincronizar.
3. Elige **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Instalar en la TV Aiwa

1. En la TV, activa **Fuentes desconocidas**. Normalmente está en *Ajustes → Privacidad/Seguridad → Fuentes desconocidas* (o *Instalar apps desconocidas*). Autoriza ahí la app con la que vas a abrir el APK.
2. Pasa el APK a la TV de una de estas formas:
   - Copia el APK a una memoria USB, conéctala a la TV y ábrelo con un explorador de archivos. Puedes instalar *File Commander* o *X-plore* desde Google Play.
   - Usa la app **Send Files to TV** en el teléfono y en la TV.
3. Instala el APK y abre **Galería TV** desde la fila de apps.
4. Cuando la app pida permiso para acceder a fotos y a música y audio, acepta los dos.

## Preparar las obras

- En la memoria USB, crea una carpeta llamada `Cuadros` y copia ahí tus imágenes. Si quieres, puedes organizarlas en subcarpetas, por ejemplo `Cuadros/Impresionismo`.
- Para una TV Full HD, lo ideal son imágenes de alrededor de 1920×1080. Para una TV 4K, de 3840×2160. Las imágenes más grandes también funcionan, porque la app las reduce sola.
- El nombre del archivo es el título que se muestra.
- Para la música, crea en la misma memoria USB una carpeta `Musica` y copia ahí tus MP3. Ejemplo:

```
USB/
├── Cuadros/
│   ├── Monet - Nenúfares.jpg
│   └── Van Gogh - Noche estrellada.jpg
└── Musica/
    └── Música clásica para relajarse.mp3
```

## Notas

- Si la TV se apaga sola después de horas, revisa en los ajustes de la TV *Energía → Temporizador de apagado* o *Apagado automático*. Algunas TV tienen un apagado por inactividad que se configura aparte.
- Algunas TV no muestran una memoria USB en formato NTFS. Si pasa eso, formatea la memoria en FAT32 o exFAT.
