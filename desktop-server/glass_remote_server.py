#!/usr/bin/env python3
"""
Glass Remote desktop server.

Run this on the computer you want to control. The Glass Remote Android app
finds it on your Wi-Fi network and connects with the 6-digit PIN printed here.

    pip install -r requirements.txt
    python glass_remote_server.py

Options:
    --port 47800        WebSocket port (UDP discovery always uses port + 1)
    --pin 123456        Use this PIN (default: a random one, created once and reused)
    --name "My PC"      Name shown in the app
    --no-power          Refuse lock / sleep / restart / shutdown commands
    --verbose           Print every command received (for troubleshooting)
    --no-smoothing      Move the pointer exactly as messages arrive (no gliding)
"""
from __future__ import annotations

import argparse
import asyncio
import json
import platform
import secrets
import socket
import subprocess
import sys
import threading
import time

try:
    import websockets
    from pynput.keyboard import Controller as KeyboardController, Key, KeyCode
    from pynput.mouse import Button, Controller as MouseController
except ImportError:
    print("Missing dependencies. Run:  pip install -r requirements.txt")
    sys.exit(1)

PROTOCOL_VERSION = 1
DISCOVERY_REQUEST = b"GLASSREMOTE_DISCOVER"
SYSTEM = platform.system()  # "Windows", "Darwin", "Linux"

mouse = MouseController()
keyboard = KeyboardController()

BUTTONS = {"left": Button.left, "right": Button.right, "middle": Button.middle}

# Names the app sends for special keys -> pynput keys.
KEYS: dict[str, Key] = {
    "enter": Key.enter, "esc": Key.esc, "tab": Key.tab, "backspace": Key.backspace,
    "delete": Key.delete, "space": Key.space, "up": Key.up, "down": Key.down,
    "left": Key.left, "right": Key.right, "home": Key.home, "end": Key.end,
    "pageup": Key.page_up, "pagedown": Key.page_down, "capslock": Key.caps_lock,
    "ctrl": Key.ctrl, "alt": Key.alt, "shift": Key.shift, "meta": Key.cmd,
    **{f"f{i}": getattr(Key, f"f{i}") for i in range(1, 13)},
}
for _name in ("insert", "print_screen"):
    if hasattr(Key, _name):
        KEYS[_name.replace("_", "")] = getattr(Key, _name)

MEDIA: dict[str, Key] = {
    "play_pause": Key.media_play_pause, "next": Key.media_next,
    "prev": Key.media_previous, "vol_up": Key.media_volume_up,
    "vol_down": Key.media_volume_down, "mute": Key.media_volume_mute,
}

# "primary" is Cmd on macOS and Ctrl elsewhere, so shortcuts like copy/paste
# work on every OS without the app having to know which one it talks to.
PRIMARY = Key.cmd if SYSTEM == "Darwin" else Key.ctrl


def resolve_key(name: str):
    name = name.lower()
    if name == "primary":
        return PRIMARY
    if name in KEYS:
        return KEYS[name]
    if len(name) == 1:
        return KeyCode.from_char(name)
    raise ValueError(f"unknown key: {name}")


def press_combo(key_name: str, mods: list[str]) -> None:
    mod_keys = [resolve_key(m) for m in mods]
    key = resolve_key(key_name)
    for m in mod_keys:
        keyboard.press(m)
    try:
        keyboard.press(key)
        keyboard.release(key)
    finally:
        for m in reversed(mod_keys):
            keyboard.release(m)


def power_action(action: str) -> None:
    commands = {
        "Windows": {
            "lock": ["rundll32.exe", "user32.dll,LockWorkStation"],
            "sleep": ["rundll32.exe", "powrprof.dll,SetSuspendState", "0,1,0"],
            "restart": ["shutdown", "/r", "/t", "0"],
            "shutdown": ["shutdown", "/s", "/t", "0"],
        },
        "Darwin": {
            "lock": ["pmset", "displaysleepnow"],
            "sleep": ["pmset", "sleepnow"],
            "restart": ["osascript", "-e", 'tell app "System Events" to restart'],
            "shutdown": ["osascript", "-e", 'tell app "System Events" to shut down'],
        },
        "Linux": {
            "lock": ["loginctl", "lock-session"],
            "sleep": ["systemctl", "suspend"],
            "restart": ["systemctl", "reboot"],
            "shutdown": ["systemctl", "poweroff"],
        },
    }
    cmd = commands.get(SYSTEM, {}).get(action)
    if not cmd:
        raise ValueError(f"unsupported power action: {action}")
    subprocess.Popen(cmd)


def local_ip() -> str:
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("10.255.255.255", 1))
        return s.getsockname()[0]
    except OSError:
        return "127.0.0.1"
    finally:
        s.close()


class PointerGlide(threading.Thread):
    """
    Moves the pointer in small steps at a steady rate.

    Phone Wi-Fi tends to deliver trackpad messages in bursts. Applied directly,
    each burst is one big jump and the cursor looks like it runs at a few frames
    per second. Here incoming movement is added to a pending total, and a timer
    thread moves the pointer a share of it every few milliseconds, so a burst
    becomes a glide that finishes within about 25 ms.
    """

    RATE_HZ = 250
    SHARE = 0.5  # fraction of the pending movement applied per tick
    SNAP = 3     # pixels: when this little is left, finish in one step

    def __init__(self):
        super().__init__(daemon=True)
        self.lock = threading.Lock()
        self.pending = [0.0, 0.0]

    def add(self, dx: float, dy: float) -> None:
        with self.lock:
            self.pending[0] += dx
            self.pending[1] += dy

    def flush(self) -> None:
        """Apply all pending movement now (before a click, so it lands in the right place)."""
        with self.lock:
            dx, dy = round(self.pending[0]), round(self.pending[1])
            self.pending = [0.0, 0.0]
        if dx or dy:
            mouse.move(dx, dy)

    @staticmethod
    def _step(remaining: float, share: float) -> int:
        if abs(remaining) <= PointerGlide.SNAP:
            return round(remaining)
        return int(remaining * share)

    def run(self) -> None:
        period = 1 / self.RATE_HZ
        while True:
            time.sleep(period)
            with self.lock:
                sx = self._step(self.pending[0], self.SHARE)
                sy = self._step(self.pending[1], self.SHARE)
                self.pending[0] -= sx
                self.pending[1] -= sy
            if sx or sy:
                try:
                    mouse.move(sx, sy)
                except Exception:
                    pass


def tailscale_ip() -> str | None:
    """This computer's Tailscale address (100.64.0.0/10), if Tailscale is running."""
    import ipaddress
    cgnat = ipaddress.ip_network("100.64.0.0/10")
    candidates: list[str] = []
    # Routing toward Tailscale's own service address picks the Tailscale interface.
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("100.100.100.100", 53))
        candidates.append(s.getsockname()[0])
    except OSError:
        pass
    finally:
        s.close()
    try:
        out = subprocess.run(["tailscale", "ip", "-4"], capture_output=True, text=True, timeout=3)
        candidates += out.stdout.split()
    except (OSError, subprocess.SubprocessError):
        pass
    for ip in candidates:
        try:
            if ipaddress.ip_address(ip) in cgnat:
                return ip
        except ValueError:
            continue
    return None


def saved_pin() -> str:
    """A random PIN made on first run and kept in ~/.glass_remote_pin, so the phone's saved PIN keeps working."""
    import pathlib
    path = pathlib.Path.home() / ".glass_remote_pin"
    try:
        pin = path.read_text().strip()
        if len(pin) == 6 and pin.isdigit():
            return pin
    except OSError:
        pass
    pin = f"{secrets.randbelow(1_000_000):06d}"
    try:
        path.write_text(pin)
    except OSError:
        pass  # can't save it: still works, just a new PIN next time
    return pin


class Server:
    def __init__(self, port: int, pin: str, name: str, allow_power: bool, verbose: bool = False,
                 smoothing: bool = True):
        self.port, self.pin, self.name, self.allow_power = port, pin, name, allow_power
        self.verbose = verbose
        self.glide = PointerGlide() if smoothing else None
        if self.glide:
            self.glide.start()
        self.scroll_remainder = [0.0, 0.0]

    def handle(self, msg: dict) -> dict | None:
        t = msg.get("t")
        if t in ("click", "down", "up") and self.glide:
            self.glide.flush()
        if t == "move":
            dx, dy = int(msg.get("dx", 0)), int(msg.get("dy", 0))
            if self.glide:
                self.glide.add(dx, dy)
            else:
                mouse.move(dx, dy)
        elif t == "click":
            btn = BUTTONS.get(msg.get("b", "left"), Button.left)
            mouse.click(btn, max(1, min(3, int(msg.get("n", 1)))))
        elif t == "down":
            mouse.press(BUTTONS.get(msg.get("b", "left"), Button.left))
        elif t == "up":
            mouse.release(BUTTONS.get(msg.get("b", "left"), Button.left))
        elif t == "scroll":
            # Accumulate fractional scroll so slow swipes still scroll.
            self.scroll_remainder[0] += float(msg.get("dx", 0))
            self.scroll_remainder[1] += float(msg.get("dy", 0))
            sx, sy = int(self.scroll_remainder[0]), int(self.scroll_remainder[1])
            if sx or sy:
                self.scroll_remainder[0] -= sx
                self.scroll_remainder[1] -= sy
                mouse.scroll(sx, sy)
        elif t == "text":
            keyboard.type(str(msg.get("s", ""))[:2000])
        elif t == "key":
            press_combo(str(msg.get("k", "")), [str(m) for m in msg.get("mods", [])])
        elif t == "media":
            key = MEDIA.get(msg.get("a", ""))
            if key is None:
                raise ValueError("unknown media action")
            keyboard.press(key)
            keyboard.release(key)
        elif t == "power":
            if not self.allow_power:
                return {"t": "error", "msg": "Power controls are disabled on this computer"}
            power_action(str(msg.get("a", "")))
        elif t == "ping":
            return {"t": "pong"}
        else:
            raise ValueError(f"unknown message type: {t}")
        return None

    async def client(self, ws) -> None:
        peer = ws.remote_address[0] if ws.remote_address else "?"
        try:
            first = json.loads(await asyncio.wait_for(ws.recv(), timeout=15))
        except Exception:
            await ws.close()
            return
        if first.get("t") != "auth" or not secrets.compare_digest(str(first.get("pin", "")), self.pin):
            print(f"[x] Rejected {peer}: wrong PIN")
            await asyncio.sleep(1.0)  # slow down PIN guessing
            await ws.send(json.dumps({"t": "auth_fail"}))
            await ws.close()
            return
        print(f"[+] {peer} connected")
        await ws.send(json.dumps({"t": "auth_ok", "name": self.name, "os": SYSTEM, "v": PROTOCOL_VERSION}))
        try:
            async for raw in ws:
                if self.verbose:
                    print(f"    {raw}")
                try:
                    reply = self.handle(json.loads(raw))
                except Exception as e:  # bad message: report it, keep the session
                    reply = {"t": "error", "msg": str(e)}
                if reply:
                    await ws.send(json.dumps(reply))
        except websockets.ConnectionClosed:
            pass
        finally:
            print(f"[-] {peer} disconnected")


class DiscoveryProtocol(asyncio.DatagramProtocol):
    def __init__(self, server: Server):
        self.server = server

    def connection_made(self, transport):
        self.transport = transport

    def datagram_received(self, data, addr):
        if data.strip() == DISCOVERY_REQUEST:
            reply = {"name": self.server.name, "port": self.server.port, "os": SYSTEM, "v": PROTOCOL_VERSION}
            self.transport.sendto(json.dumps(reply).encode(), addr)


async def main() -> None:
    # Show each line straight away, even when output goes to a file or log.
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(line_buffering=True)
    p = argparse.ArgumentParser(description="Glass Remote desktop server")
    p.add_argument("--port", type=int, default=47800)
    p.add_argument("--pin", default=None, help="fixed 6-digit PIN (default: one created on first run and reused)")
    p.add_argument("--name", default=socket.gethostname())
    p.add_argument("--no-power", action="store_true", help="disable lock/sleep/restart/shutdown")
    p.add_argument("--verbose", action="store_true", help="print every command received")
    p.add_argument("--no-smoothing", action="store_true", help="move the pointer exactly as messages arrive")
    args = p.parse_args()

    pin = args.pin or saved_pin()
    server = Server(args.port, pin, args.name, not args.no_power, args.verbose, not args.no_smoothing)

    loop = asyncio.get_running_loop()
    await loop.create_datagram_endpoint(
        lambda: DiscoveryProtocol(server), local_addr=("0.0.0.0", args.port + 1), allow_broadcast=True
    )
    async with websockets.serve(server.client, "0.0.0.0", args.port, max_size=64 * 1024):
        print("=" * 46)
        print("  Glass Remote server is running")
        print(f"  Computer : {args.name}")
        print(f"  Wi-Fi    : {local_ip()}:{args.port}")
        ts = tailscale_ip()
        if ts:
            print(f"  Remote   : {ts}:{args.port}  (Tailscale)")
        print(f"  PIN      : {pin}")
        print("=" * 46)
        print("Open Glass Remote on your phone and enter the PIN.")
        if ts:
            print("Away from home? Turn on Tailscale on your phone and use the Remote address.")
        else:
            print("To use it away from home, install Tailscale (see README).")
        print("Press Ctrl+C to stop.\n")
        await asyncio.Future()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        print("\nStopped.")
