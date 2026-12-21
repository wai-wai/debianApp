#include <stdio.h>
int main(int argc, char **argv) {
    for (int i = 0; i < argc; i++) printf("a%d=%s\n", i, argv[i]);
    printf("static-interp ok\n");
    return 7;
}
