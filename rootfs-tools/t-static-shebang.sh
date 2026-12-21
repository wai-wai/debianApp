cd /tmp || exit 1
gcc -static -O0 -o /tmp/si /tmp/si.c 2>&1 | tail -3
echo build_rc=$?
printf '#!/tmp/si  AA\n' > /tmp/ss.sh
chmod 755 /tmp/ss.sh
/tmp/ss.sh X Y
echo run_rc=$?
