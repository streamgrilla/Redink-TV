# Configurar Discord Rich Presence

Redink TV utiliza el Application ID de una aplicación de Discord para enviar Rich Presence al cliente local de Discord.

1. Creá una aplicación en Discord Developer Portal.
2. Copiá su **Application ID** (no es un bot token).
3. Abrí la primera vez Redink TV: crea `discord-rpc.json` en la carpeta de datos de usuario de Electron y muestra su ruta en el registro de la aplicación.
4. Editá ese archivo para dejarlo así:

```json
{
  "clientId": "TU_DISCORD_APPLICATION_ID"
}
```

5. Cerrá y volvé a abrir Redink TV. Discord Desktop debe estar ejecutándose en el mismo equipo.

Se puede evitar el archivo usando la variable de entorno `REDINK_DISCORD_CLIENT_ID`.

El estado muestra el nombre de la aplicación, el video en curso, el reloj transcurrido y su duración. Al pausar, el estado muestra la posición congelada y la duración. Si Discord no está abierto o no se configuró el ID, la reproducción local no se ve afectada.
