# Discord Rich Presence

Redink TV uses Discord Rich Presence with the Application ID already configured in the desktop app.

No manual configuration, bot token, or Discord bot is needed. Keep **Discord Desktop open on the same computer** while Redink TV is running.

The activity displays the current video on its own line and the playback clock separately:
- **Video:** current video name, shown in the activity details line.
- **Playing:** Discord's native elapsed/total clock, driven by the video's real playback position and duration. The clock advances automatically while the video plays; no once-per-second RPC polling is needed.
- **Paused:** the current position and total duration remain frozen in the state line.
- **Metadata not ready:** no guessed duration or "Duración desconocida" message is displayed. The total appears as soon as the video metadata becomes available.

The player reads the values directly from the HTML video element (currentTime and duration). Seeking and resuming playback reset the Rich Presence timestamps to the actual video position.

The application reconnects if Discord is temporarily closed and clears the activity when the player closes or has no active video.

An optional REDINK_DISCORD_CLIENT_ID environment variable or discord-rpc.json in Electron's user data directory can override the built-in Application ID. Never put a bot token in either location.
