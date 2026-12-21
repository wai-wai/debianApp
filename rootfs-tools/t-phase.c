#include <stdio.h>
#include <fcntl.h>
#include <errno.h>
#include <string.h>
#include <unistd.h>

int main(void) {
    errno = 0;
    int a = access("/etc/hostname", F_OK);
    printf("1 access      rc=%d errno=%d (%s)\n", a, errno, strerror(errno));

    errno = 0;
    int fd = open("/etc/hostname", O_RDONLY);
    printf("2 open        fd=%d errno=%d (%s)\n", fd, errno, strerror(errno));
    if (fd >= 0) close(fd);

    errno = 0;
    a = access("/etc/hostname", F_OK);
    printf("3 access      rc=%d errno=%d (%s)\n", a, errno, strerror(errno));

    errno = 0;
    fd = open("/etc/hostname", O_RDONLY);
    printf("4 open        fd=%d errno=%d (%s)\n", fd, errno, strerror(errno));
    if (fd >= 0) close(fd);

    /* statx 走 syscall(291)：Android 10 上被 seccomp 拦 */
    struct { char b[256]; } buf;
    errno = 0;
    long r = syscall(291, -100 /*AT_FDCWD*/, "/etc/hostname", 0, 0xFFF, &buf);
    printf("5 statx       rc=%ld errno=%d (%s)\n", r, errno, strerror(errno));

    errno = 0;
    fd = open("/etc/hostname", O_RDONLY);
    printf("6 open        fd=%d errno=%d (%s)\n", fd, errno, strerror(errno));
    if (fd >= 0) close(fd);
    return 0;
}