# Discord Rich Presence

Redink TV uses Discord Rich Presence with the Application ID already configured in the desktop app.

No manual configuration, bot token, or Discord bot is needed. Keep **Discord Desktop open on the same computer** while Redink TV is running.

The activity displays:
- **Title:** Redink TV - Redink Rewind 2026.
- **Video:** current video name.
- **Playing time:** live elapsed-time clock while the video plays.
- **Duration:** total video duration; when paused, the state also shows the frozen current position and total duration.

The application reconnects if Discord is temporarily closed and clears the activity when the player closes or has no active video.

An optional `REDINK_DISCORD_CLIENT_ID` environment variable or `discord-rpc.json` in Electron's user data directory can override the built-in Application ID. Never put a bot token in either location.
