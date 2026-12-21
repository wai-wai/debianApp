F=/data/user/0/com.agentos.vmprobe/files/rootfs
LD=$F/lib/ld-linux-aarch64.so.1
LIB=$F/usr/lib/aarch64-linux-gnu:$F/lib/aarch64-linux-gnu
echo "--- perl -v ---"
$LD --library-path $LIB $F/usr/bin/perl -v 2>&1 | head -6
echo "--- perl socket ---"
$LD --library-path $LIB $F/usr/bin/perl -MIO::Socket::INET -e 'print "socket-ok\n"' 2>&1 | head -6
echo "--- python3 exists? ---"
ls -l $F/usr/bin/python3 2>&1