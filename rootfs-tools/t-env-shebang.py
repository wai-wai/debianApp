#!/usr/bin/env python3
import sys, platform
print("env-shebang ok, py", sys.version.split()[0], platform.machine())
print("args:", sys.argv[1:])