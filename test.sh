#!/bin/bash
set -eu
cd "$(dirname "$0")"
mkdir -p build/test
javac -d build/test src/io/desklink/Link.java Probe.java
timeout 20 python3 linux/test_link.py
gcc -Wall -Wextra -O2 linux/channel.c -lbluetooth -o linux/channel
python3 linux/test_bluetooth.py
python3 linux/test_features.py
python3 linux/test_history.py
