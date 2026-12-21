#!/bin/sh
echo "== ver"
python3 -V; echo "rc=$?"
gcc --version | head -1
echo "== ls root"
ls -la / | head -6; echo "rc=$?"
echo "== ls -l abs file"
ls -l /etc/hostname /etc/hosts /etc/passwd; echo "rc=$?"
echo "== cat"
cat /etc/hostname; echo "rc=$?"
echo "== df"
df -h / | tail -1
echo "== du"
du -sh /usr/lib 2>/dev/null | tail -1
echo "== find"
find /etc -maxdepth 1 -name 'host*' 2>/dev/null; echo "rc=$?"
echo "== tar list"
tar -tzf /tmp/e.tgz 2>&1 | head -3
echo "== apt simulate"
apt-get -s install -y hello 2>&1 | tail -3; echo "rc=$?"
echo "== pip"
python3 -c "import sys;print(sys.version.split()[0])"; echo "rc=$?"
echo "== DONE"