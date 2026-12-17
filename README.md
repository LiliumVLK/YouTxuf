# YouTxuf

YouTxuf es un cliente de YouTube para Android **sin anuncios**: ni en los vídeos ni en los Shorts.
Permite **descargar** el contenido, tanto en formato vídeo como solo el audio.
Reproductor propio con gestos, ventana flotante y sonido con la pantalla apagada.
Se irá **actualizando** con el tiempo, con mejoras y arreglos cuando YouTube cambie su web.
Proyecto personal y no oficial: no está afiliado a YouTube ni a Google.

**English** · YouTxuf is an **ad-free** YouTube client for Android: no ads in videos or Shorts.
It lets you **download** content, either as video or as audio only.
Custom player with gestures, picture-in-picture and background audio.
It will keep being **updated** over time, with improvements and fixes whenever YouTube changes its site.
Personal, unofficial project: not affiliated with YouTube or Google.

Hecha sobre la web móvil de YouTube (`m.youtube.com`), con reproductor e interfaz propios.

> «YouTube» es una marca de Google LLC.

## Qué hace

- Vídeos y Shorts sin anuncios.
- Reproductor propio: gestos (doble toque ±10 s, mantener pulsado = 2×, con un segundo dedo = 4×), ventana flotante, sonido con la pantalla apagada, elección de calidad («máxima posible» por defecto).
- Descarga de vídeos y de audio.
- Comentarios rediseñados: «me gusta» con un toque, respuestas al tocar el comentario, editar los tuyos.
- Listas de reproducción con panel de lista, Mix de música al elegir una canción, vídeo siguiente como en la app oficial.
- Publicaciones con visor de imágenes a pantalla completa.
- Envío a la tele (Chromecast) e inicio de sesión en teles con QR.
- Seis idiomas: euskera, español, inglés, francés, chino e hindi; se elige al abrir la app por primera vez y se puede cambiar en los ajustes.
- Aviso dentro de la app cuando hay una versión nueva en GitHub.
- GIF visibles en los comentarios.
- Tema oscuro y claro, animaciones de entrada, copia de seguridad de los ajustes.
- Apartado «Cambios de YouTube para YouTxuf»: la app comprueba sola qué piezas de la web de YouTube siguen funcionando.

## Instalar

Descarga el APK de la sección **Releases** e instálalo (Android 8.0 o posterior). Hay que permitir la instalación desde el navegador o el gestor de archivos.

## Compilar

Requisitos: JDK 17 y el SDK de Android (plataforma 35).

```
gradle :app:assembleRelease
```

El APK queda en `app/build/outputs/apk/release/`. Sin un archivo `keystore.properties` en la raíz se firma con la clave de pruebas de Android (ver el comentario en `app/build.gradle`).

## Aviso

YouTxuf depende de la web de YouTube, que cambia a menudo y sin avisar: alguna función puede dejar de ir de un día para otro. Usarla puede ir contra las condiciones de servicio de YouTube; cada cual es responsable del uso que haga.

Incluye las listas de filtros EasyList, EasyList Spanish, EasyPrivacy y Peter Lowe's, y un archivo de hosts, cada uno con su propia licencia (ver las cabeceras de los archivos en `app/src/main/assets/lists/`). Usa NewPipeExtractor (GPL-3.0), jump3r (LGPL), ZXing (Apache-2.0) y AndroidX.

## Licencia

Este repositorio **no tiene licencia**: todos los derechos reservados. El código se publica para poder verlo; no se concede permiso para reutilizarlo ni redistribuirlo.
