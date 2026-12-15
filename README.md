# DeskLink

Control a Linux desktop from an Android phone. DeskLink combines a trackpad, media controls, a live system monitor, customizable shortcuts, and small file transfers. Bluetooth is the primary connection. No account or cloud relay is required.

[Download the Android APK](https://github.com/YusufZahidKaraca/DeskLink/releases/latest/download/DeskLink.apk) · [Release notes](https://github.com/YusufZahidKaraca/DeskLink/releases/latest)

![DeskLink on Linux with sample media, system readings and transfer history](docs/desktop.png)

## Start here

**Phone** · Android 11 or later, with Bluetooth Classic. Install the APK from the latest release or build it locally. For an upgrade, use the same signing key as the previous installation.

**Computer** · Linux with KDE Plasma, BlueZ, GTK 4, Python 3.10+, PyGObject, dbus-python, a C compiler, BlueZ development headers, xdg-user-dirs, and the XDG RemoteDesktop portal. The portal must support pointer and keyboard access.

From a source checkout on the desktop, run the user-level installer once.

```sh
./install.sh
```

1. Open **DeskLink** from the applications menu. Select **Pair a phone** to open KDE Bluetooth settings and pair your phone. Return to DeskLink and press **Refresh**.
2. On Android, tap **Connect via Bluetooth** and allow nearby device access. Leave this screen open.
3. On Linux, choose the phone and press **Connect**. Confirm the computer on the phone and approve the desktop control dialog.
4. Use **Disconnect** on either device to stop the session. The desktop remembers the last connected phone and tries it again at startup. The phone must still be listening.

## What you can do

| View | Controls |
| --- | --- |
| Home | See the active track, artist and player. Play, pause or skip. Use Edit to assign shortcuts. |
| Pad | Move with one finger, tap to click, or scroll with two fingers. |
| Share | Send a file or explicitly share clipboard text. |
| Monitor | Follow CPU, memory, GPU and home filesystem usage, network throughput and uptime. |
| Slides | Focus a presentation on the desktop. Navigate with arrow keys and track elapsed time. |
| Linux dashboard | Monitor the computer locally, control playback, ring the connected phone, send files, share clipboard text, open a screenshot tool or lock the session. |

### Which music player appears?

DeskLink reads the Linux MPRIS interface over the session bus. A playing session wins over a paused one. When multiple sessions play, DeskLink keeps the current one if possible. Compatible browsers, VLC, Spotify and other MPRIS clients can provide metadata. Private tabs, unsupported applications and disabled media integration may expose no information. DeskLink does not capture audio or identify songs from sound. The artwork is decorative.

### System counters

The desktop samples Linux counters approximately every 1.5 seconds. GPU utilization comes from DRM sysfs or nvidia-smi when available. Unavailable data is shown separately from a measured zero. Network rates include Wi-Fi and Ethernet interfaces. Disk use refers to the filesystem containing your home directory.

### Transfers and privacy

- Send one file at a time, up to 8 MiB. Bluetooth throughput varies. Both sides buffer the file in memory and check SHA-256 before presenting a save prompt. Data crosses the link before the prompt. Declining discards it.
- Accepted files go into **Downloads/DeskLink**. An interrupted transfer must be restarted. A completed send is distinct from a save confirmation.
- Clipboard sharing is manual, text-only and limited to 4,096 characters. You must approve the copy on the receiving device.
- Treat a paired phone as a trusted remote. While connected, it can see media metadata and system usage, move the pointer, press the supported keys, launch predefined shortcuts and lock the desktop. Locking the computer does not explicitly disconnect DeskLink. Disconnect when finished.
- The desktop uses a Bluetooth Classic RFCOMM service on a bonded device. Security depends on system pairing and Bluetooth link encryption. The file digest detects corruption. No remote shell command is accepted.
- Some actions depend on local programs such as VS Code, Spectacle and loginctl. Ringing respects the phone's audio settings.

## Optional Wi-Fi remote

For basic control without Bluetooth, install qrencode and iproute2. Run `python3 linux/desklink.py` on a trusted LAN, approve the desktop portal and scan the terminal QR code in the Android Wi-Fi mode. The default UDP port is 57483. Set DESKLINK_IP or DESKLINK_PORT to override it. Host firewalls or client isolation can prevent a connection.

The QR code contains a temporary secret. Commands use HMAC-SHA256 and increasing sequence numbers. Traffic is not encrypted. The pairing window lasts two minutes and an idle session expires after fifteen seconds. Live telemetry, shortcut launching and transfers require the Bluetooth controller.

## Development

The Android client uses native Java and Android Views. The desktop uses GTK 4, D-Bus, BlueZ and a small C helper for SDP service discovery. The SDK build uses JDK 21+, Android SDK Platform 35, Build Tools 35.0.1, Bash, curl, Python 3 and coreutils.

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
./test.sh
./build.sh
```

The build downloads [ZXing Core 3.5.3](https://github.com/zxing/zxing) (Apache-2.0) from Maven Central, checks its SHA-256 digest and creates a development-signed APK at `dist/DeskLink.apk`. Do not publish the development keystore. Use a dedicated signing process for production releases.

The tests cover Java/Python UDP loopback, command validation, Bluetooth service identity, mocked desktop input and MPRIS sessions, system counters, file boundaries, corruption and duplicate filenames. Before release, verify pairing, permissions, touch gestures, song changes, send/receive and disconnect on real hardware. The development build has not completed that hardware check.

To check the GTK layout on a logged-in desktop, run `python3 linux/test_window.py`. It opens a temporary window with synthetic readings and never pairs a phone.

## Version 0.4 · Layout and file history

The desktop arranges the connection controls and dashboard side by side on laptops. Larger windows put the player next to the system monitor. Narrow windows stack the sections. Each resource has a separate usage bar.

On Android, open **Share** in the bottom navigation. On Linux, use **Transfers**. Filter by **All**, **Sent** or **Received**. The 50 latest transfer records are stored locally on each device, including file name, size, direction, timestamp, status and a transfer identifier. The history contains no file contents or clipboard text. Clear history removes the records on that device and keeps the files.

**Awaiting approval** means the sender has finished writing the file to the connection. **Saved** requires a successful local save or a confirmation from the receiver. Use version 0.4 on both devices for matching receipts and decline notifications. Earlier transfers cannot be reconstructed.
