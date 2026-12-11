Glass Remote: control your computer from your Android phone, with a frosted liquid-glass interface.

## Downloads
- **GlassRemote-x.y.z.apk**: the Android app (Android 8.0 or newer). Open it on your phone and allow installing from your browser or file manager when asked.
- **GlassRemote-Server-x.y.z.zip**: the server to run on your computer (Windows, macOS or Linux, Python 3.9+).

## Quick start
1. On your computer, unzip the server and run:
   ```
   pip install -r requirements.txt
   python glass_remote_server.py
   ```
   Note the 6-digit PIN it prints.
2. On your phone (same Wi-Fi), open Glass Remote, tap your computer and enter the PIN.

## Features
- Trackpad: move, tap to click, two-finger tap to right-click, two-finger scroll, hold-and-drag
- Keyboard: live typing, Ctrl/Alt/Shift/Win (Cmd) modifiers, arrows, F1–F12, one-tap shortcuts
- Media: play/pause, next/previous, volume, mute, and a slideshow clicker
- System: lock, sleep, restart, shut down (with confirmation)
- Finds computers on your Wi-Fi automatically and reconnects after a dropped connection

Use it only on a network you trust: the connection is protected by the PIN but not encrypted. See the README for macOS and Linux notes.
