#include <stdio.h>
#include <fcntl.h>
#include <errno.h>
#include <string.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <sys/stat.h>
#include <linux/stat.h>

int main(void) {
    struct statx b;
    memset(&b, 0, sizeof b);
    errno = 0;
    long r = syscall(291 /*statx*/, AT_FDCWD, "/etc/hostname", 0, 0xFFF, &b);
    printf("raw statx: r=%ld errno=%d (%s)\n", r, errno, strerror(errno));
    errno = 0;
    long r2 = syscall(291, AT_FDCWD, "/etc/hostname", 0x100 /*AT_STATX_DONT_SYNC?*/, 0, &b);
    printf("mask=0:    r=%ld errno=%d (%s)\n", r2, errno, strerror(errno));
    errno = 0;
    long r3 = syscall(291, AT_FDCWD, "/data/user/0/com.agentos.vmprobe/files/rootfs/etc/hostname", 0, 0xFFF, &b);
    printf("hostpath:  r=%ld errno=%d (%s)\n", r3, errno, strerror(errno));
    return 0;
}