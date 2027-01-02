# Discord Rich Presence

Redink TV uses Discord Rich Presence with the Application ID already configured in the desktop app.

No manual configuration, bot token, or Discord bot is needed. Keep **Discord Desktop open on the same computer** while Redink TV is running.

The activity keeps the video name and timing on separate lines:
- **Video:** current video name, shown in the activity details line.
- **Playing:** Discord's native elapsed-time clock counts up from the video's real current playback position. The lower state line shows the total video duration.
- **Paused:** the state line freezes both values as current position / total duration.
- **Metadata not ready:** no guessed duration or "Duración desconocida" message is displayed. The total appears as soon as the video metadata becomes available.

The player reads the values directly from the HTML video element (currentTime and duration). Seeking and resuming playback reset the elapsed timestamp to the actual video position. Only the start timestamp is used, so Discord counts up rather than showing a remaining-time countdown.

The application reconnects if Discord is temporarily closed and clears the activity when the player closes or has no active video.

An optional REDINK_DISCORD_CLIENT_ID environment variable or discord-rpc.json in Electron's user data directory can override the built-in Application ID. Never put a bot token in either location.
