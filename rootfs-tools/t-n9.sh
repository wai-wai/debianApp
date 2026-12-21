echo "== os"
head -2 /etc/os-release
echo "== pwd"
/usr/bin/pwd
echo "== ls -l abs"
ls -l /etc/hostname /etc/passwd
echo "== df"
df -h /
echo "== uname"
uname -a
echo "== statx"
stat /etc/hostname | head -3
echo "== DONE"
