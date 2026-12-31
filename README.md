# NEAVE TV — recreación HTML

Recreación no oficial inspirada en la experiencia clásica de Neave TV. Es una web estática: no requiere Node.js, paquetes ni compilación.

## Probar en GitHub Codespaces

1. Copiá `index.html` a la carpeta raíz del repositorio (o subí esta carpeta al repositorio).
2. Abrí la terminal del Codespace.
3. Ejecutá:

   ```bash
   ./start.sh
   ```

   (Equivale a ejecutar `python3 -m http.server 8000 --bind 0.0.0.0`.)

4. Abrí la pestaña **Ports / Puertos** de Codespaces. Si el puerto `8000` no aparece, elegí **Add port / Agregar puerto** y escribí `8000`.
5. En el puerto `8000`, pulsá **Open in Browser / Abrir en navegador**. La visibilidad puede quedarse en **Private**.

También podés usar el botón de vista previa que aparece cuando Codespaces detecta `http://localhost:8000` en la terminal.

## Uso local

Abrí una terminal en la carpeta del proyecto y ejecutá el mismo comando `python3 -m http.server 8000`. Después entrá a `http://localhost:8000`.

## Controles

- **Encender / Apagar**: inicia o pausa la reproducción.
- **Cambiar canal**: elige otro video al azar.
- **Auto: Sí / No**: cambia de canal cada 45 segundos.
- **Volumen / Silencio**: controla el audio.
- **Pantalla completa**: expande el televisor.
- Teclas: `Espacio` pausa/reproduce, `→` cambia de canal, `M` silencia y `F` activa pantalla completa.

## Videos y licencias

Los videos se insertan desde sus publicaciones originales de YouTube. No se copian ni se alojan dentro del repositorio. Los créditos y enlaces a las licencias están visibles dentro de la web.

- Big Buck Bunny — Blender Foundation — CC BY 3.0.
- Coffee Run — Blender Foundation — CC BY 4.0.
- Glass Half — Blender Foundation — CC BY 4.0.
- The Daily Dweebs — Blender Foundation — CC BY 4.0.

Los enlaces externos requieren conexión a Internet. YouTube puede impedir una inserción en algunos navegadores, redes o regiones; en ese caso, el proyecto muestra la opción de abrir el video original.

## Alcance

Esta es una primera versión funcional de la experiencia de televisión aleatoria. No es una copia oficial de Neave TV y no está afiliada ni respaldada por Neave o Blender Foundation.
