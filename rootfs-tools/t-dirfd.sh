#!/bin/sh
echo "=== A: 绝对路径 ls ==="
ls -l /var/lib/apt/lists/ 2>&1 | head -4
echo "=== B: 先进目录再 ls ==="
cd /var/lib/apt/lists && ls -l 2>&1 | head -4
echo "=== C: stat 相对名 ==="
cd /var/lib/apt/lists && stat -c '%n %s' *.InRelease 2>&1 | head -4
echo "=== D: find 递归 ==="
find /etc/apt -maxdepth 1 -name '*.list' 2>&1 | head -4
echo "=== E: du 递归小目录 ==="
du -sh /etc/apt 2>&1 | tail -2
echo "=== F: tar 列包 ==="
tar -czf /tmp/e.tgz /etc/apt/sources.list 2>&1 && tar -tzf /tmp/e.tgz 2>&1 | head -3
echo "=== G: cp 相对路径 ==="
cd /tmp && cp e.tgz e2.tgz && ls -l e2.tgz
echo "=== END ==="