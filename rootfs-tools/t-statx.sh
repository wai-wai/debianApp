#!/bin/sh
cd /tmp
gcc -O0 -o tstatx t-statx.c 2>&1 | head -5
ls -l /tmp/tstatx 2>&1
/tmp/tstatx