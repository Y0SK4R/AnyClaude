# Glass Remote

Control your computer from your Android phone: trackpad, keyboard, media keys,
slideshow clicker and power controls, with a frosted "liquid glass" interface.

![Glass Remote screens: connect, trackpad, keyboard, media, system](docs/screenshots.png)

It has two parts:

| Part | Where it runs | Folder |
|------|---------------|--------|
| **Glass Remote app** | Your Android phone (Android 8.0+) | [`android/`](android) |
| **Glass Remote server** | The computer you want to control (Windows, macOS or Linux) | [`desktop-server/`](desktop-server) |

## Setup

### 1. Start the server on your computer

**Windows:** download `GlassRemote-Server-x.y.z-Windows.exe` from the
[Releases page](https://github.com/Y0SK4R/AnyClaude/releases) and double-click
it. No Python needed. If SmartScreen says it's an unrecognized app, click
**More info → Run anyway**. Keep its window open while you use the remote.

**macOS / Linux (or Windows with Python):** you need Python 3.9 or newer.

```bash
cd desktop-server
pip install -r requirements.txt
python glass_remote_server.py
```

It prints the computer's address and a **6-digit PIN**:

```
==============================================
  Glass Remote server is running
  Computer : my-desktop
  Wi-Fi    : 192.168.1.20:47800
  Remote   : 100.84.12.7:47800  (Tailscale)
  PIN      : 482913
==============================================
```

Allow Python through the firewall if your OS asks. The server uses TCP port
47800 and UDP port 47801 (for automatic discovery).

**macOS:** grant your terminal app *Accessibility* permission
(System Settings → Privacy & Security → Accessibility), or the mouse and
keyboard won't move.

**Linux:** needs an X11 session (on Wayland, pynput can't control the pointer).

### 2. Install the app

Download `GlassRemote-x.y.z.apk` from the
[Releases page](https://github.com/Y0SK4R/AnyClaude/releases), open it on your
phone and allow "install unknown apps" for your browser or file manager when
Android asks.

### 3. Connect

Keep the phone on the same Wi-Fi as the computer. Open Glass Remote; your
computer shows up under **On this Wi-Fi**. Tap it, type the PIN, and you're in.
If it doesn't show up (some routers block discovery), tap **Enter address
manually** and type the address the server printed.

The app reconnects to the last computer on its own next time, and keeps every
computer you've connected to under **Saved** (tap × to remove one). The server
keeps the same PIN between restarts, so saved computers keep working.

## Using it away from home

To control your computer from another house or over mobile data, use
[Tailscale](https://tailscale.com) (free for personal use). It links your phone
and computer into a private, encrypted network wherever they are, so you don't
have to open ports on your router.

1. Install Tailscale on the computer and on your phone, and sign in to both
   with the same account.
2. Restart the server. It now also prints a **Remote** address starting with
   `100.`.
3. On your phone, turn Tailscale on, open Glass Remote, tap **Enter address
   manually**, and enter that `100.x.x.x` address and the PIN.

After the first connection the computer is listed under **Saved** (marked
*Remote*), so next time it's one tap. Your Wi-Fi connection is saved too.
Set the computer not to sleep: the phone can't wake it.

Don't forward port 47800 on your router instead: that would expose the
computer to the whole internet with only a PIN and no encryption.

## What you can do

**Trackpad**
- One finger: move the pointer (it speeds up with faster swipes)
- Tap: left click · two-finger tap: right click · three-finger tap: middle click
- Two fingers: scroll
- Hold still for a moment, then drag: click-and-drag (select text, move windows)

**Keyboard**: type live into the text field, with sticky Ctrl / Alt / Shift /
Win (Cmd) modifiers, arrow keys, F1–F12, and one-tap shortcuts (copy, paste,
undo, switch app, …). Shortcuts use Cmd on a Mac and Ctrl elsewhere.

**Media**: play/pause, next/previous track, volume and mute, and a slideshow
clicker (next/back, start, end).

**System**: lock, sleep, restart, shut down (with confirmation), pointer speed,
natural scrolling and haptics settings.

## Server options

```
python glass_remote_server.py --port 47800 --pin 123456 --name "Office PC" --no-power
```

| Option | Meaning |
|--------|---------|
| `--port` | WebSocket port (discovery uses port + 1) |
| `--pin` | Use this PIN. By default a random PIN is made on first run and reused (stored in `~/.glass_remote_pin`; delete that file for a new one) |
| `--name` | Name shown in the app (default: the computer's hostname) |
| `--no-power` | Refuse lock / sleep / restart / shutdown from the phone |
| `--verbose` | Print every command received (for troubleshooting) |
| `--no-smoothing` | Move the pointer exactly as messages arrive, without gliding |

## Security

Only use this on a network you trust, such as your home Wi-Fi. Anyone who has
the PIN and is on the same network can control the computer. The connection is
not encrypted, so others on the same network could see what you type through
it; avoid typing passwords with it on shared Wi-Fi. Stop the server (Ctrl+C)
when you're not using it.

## Building the app yourself

Requirements: JDK 17+ and the Android SDK (platform 36).

```bash
cd android
./gradlew assembleRelease
```

The APK lands in `android/app/build/outputs/apk/release/`. To sign with your
own key, create `android/keystore.properties`:

```
storeFile=/path/to/your.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Without it, the release build is signed with the debug key.

### Tech

Kotlin, Jetpack Compose, [Haze](https://github.com/chrisbanes/haze) for the
real-time backdrop blur (Android 12+; older versions get a tinted fallback),
OkHttp WebSocket. The server is Python with `websockets` and `pynput`.

## Publishing a release

The **Build and release APK** workflow builds the app and creates a GitHub
release with the APK and the server zip. Run it from the repository's
**Actions** tab (**Run workflow**, then enter a version), or push a tag such as
`v1.0.1`. Bump `versionCode` and `versionName` in `android/app/build.gradle.kts`
first so phones accept the update.

To sign releases with your own key, add the repository secrets
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.
Without them the workflow uses a throwaway debug key; Android then refuses to
install a later build over an earlier one, so you'd uninstall first.
