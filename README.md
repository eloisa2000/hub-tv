# Hub para TV

Pantalla de inicio (launcher) propia para un televisor Daewoo L32V750BAS: Android 7.0, 1366 x 768 y cerca de 800 MB de memoria. Está hecha para dos cosas: abrir Nuvio y cambiar entre las consolas sin depender del botón "Source" del control.

![Inicio del hub](capturas/inicio.png)

## Qué hace

- **Apps en tarjetas:** Nuvio en grande y hasta tres más al lado. Manteniendo OK en la lista de apps se ponen en el inicio, se sacan o se desinstalan.
- **Fuentes con nombre:** HDMI 1, 2 y 3, TV y AV, con el nombre y el ícono del aparato conectado. También se abren con las teclas 1 a 5.
- **Parte al encender:** se puede dejar como inicio fijo y, si la TV abre otro launcher, el hub aparece encima cuando termina de encender.
- **Teclado:** avisa si la TV volvió a su teclado de fábrica y ayuda a poner de nuevo el elegido.
- **Clima, fondo y salvapantalla:** el clima viene de [Open-Meteo](https://open-meteo.com/), sin cuenta.
- **Configuración desde el celular:** una página dentro de la red de la casa, protegida con un código, para subir y reencuadrar imágenes. Solo existe mientras esa pantalla está abierta en la TV.

| Salvapantalla | Reencuadrar desde el celular |
| --- | --- |
| ![Salvapantalla](capturas/salvapantalla.png) | <img src="capturas/reencuadrar.png" alt="Reencuadrar una imagen" width="240"> |

## En qué televisores sirve

El inicio, las apps, el clima y las imágenes deberían andar en cualquier TV con Android 7.0 o superior, pero solo se ha usado en la Daewoo. El cambio de fuente usa un servicio propio de las placas CVTE (`com.cvte.tv.api.impl`) y no funciona en TV de otros fabricantes.

## Compilar

Es Java sin Gradle ni bibliotecas externas. `compilar.sh` corre en Bash (en Windows, Git Bash) y necesita una carpeta de herramientas con esta forma:

```
herramientas/
  jdk/<JDK 17>/bin
  bt/<build-tools de Android 14>/
  pf/android-7.0/android.jar
```

```bash
cd fuente
VERSION=7 bash compilar.sh /ruta/herramientas /ruta/temporal
```

Eso corre las pruebas, arma el APK y lo deja como `Hub-version-7.apk`. `VERSION` tiene que subir cada vez; si no, la TV no lo toma como una actualización.

### La firma

El APK se firma con `firma.jks` y su clave en `firma.clave`, en la carpeta principal. **No están en este repositorio.** Android solo deja actualizar una app si la nueva versión trae la misma firma: si se pierden, hay que desinstalar el hub de la TV e instalarlo de nuevo, y se borran sus ajustes y fotos. Si no existen, `compilar.sh` crea unas nuevas y avisa.

## Instalar

Copiar el APK a un pendrive y abrirlo en la TV con su explorador de archivos.

## Cómo está ordenado

| Archivo | Qué tiene |
| --- | --- |
| `fuente/HubActivity.java` | La pantalla de inicio y sus menús |
| `fuente/Pantalla.java` | Distribución, movimiento del foco y dibujo, sin nada propio de Android |
| `fuente/VistaHub.java` | Lleva ese dibujo a la TV y recibe el control remoto |
| `fuente/AppsActivity.java` | La lista de apps |
| `fuente/Inicio.java`, `Arranque.java` | Inicio fijo y apertura al encender |
| `fuente/Teclado.java` | Vigilancia del teclado |
| `fuente/EntradaActivity.java`, `Cvte.java` | Cambio de fuente |
| `fuente/TelefonoActivity.java`, `Servidor.java`, `pagina.html` | Configuración desde el celular |
| `fuente/pruebas/` | Pruebas (`Prueba`) y vistas previas en el computador (`Previa`, `Local`) |

## Material de terceros

- Letra [Archivo](https://github.com/Omnibus-Type/Archivo), licencia SIL OFL 1.1 (`fuente/letras/licencia-archivo.txt`).
- Nuvio, SmartTube, PlayStation y Wii U son marcas de sus dueños. Este proyecto no tiene relación con ellos.
- La lámina de planetas del fondo es una imagen aportada por quien hizo el proyecto; conviene revisar sus derechos antes de hacerlo público.
