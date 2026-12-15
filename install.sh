#!/bin/bash
set -eu
cd "$(dirname "$0")"
gcc -O2 -Wall -Wextra linux/channel.c -lbluetooth -o linux/channel
root="$HOME/.local/share/desklink"
mkdir -p "$root/linux" "$root/art" "$HOME/.local/share/applications"
install -m 755 linux/channel "$root/linux/channel"
install -m 644 linux/{controller,desklink,exchange,telemetry,panel,history}.py "$root/linux/"
install -m 644 art/{desklink,bluetooth}.svg "$root/art/"
cat > "$HOME/.local/share/applications/desklink.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=DeskLink
Comment=Connect an Android phone to control your desktop
Exec=/usr/bin/python3 "$root/linux/controller.py"
Icon=$root/art/desklink.svg
Terminal=false
Categories=Utility;
DESKTOP
desktop="$(xdg-user-dir DESKTOP)"
if [ -d "$desktop" ] && [ "$desktop" != "$HOME" ];then
  install -m 755 "$HOME/.local/share/applications/desklink.desktop" "$desktop/DeskLink.desktop"
fi
