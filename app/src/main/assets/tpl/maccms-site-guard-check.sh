#!/bin/sh
# AGENTOS-SITE-GUARD-CHECK 2026122901
# 3.5.131 网站守卫体检：只读查询 mac_group / mac_type 授权，并实测会员入口路由响应码。
# 输出由 MaccmsSiteGuard.inspectDeep() 解析：
#   SITE-GUARD-CHECK-DB g1 g t len_type len_popedom
#   SITE-GUARD-CHECK-ROUTE <http_code>
MYSQL=""
for m in mysql mariadb /usr/bin/mysql /usr/bin/mariadb; do
  if command -v "$m" >/dev/null 2>&1 || [ -x "$m" ]; then MYSQL="$m"; break; fi
done
if [ -n "$MYSQL" ]; then
  Q=$("$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B -e "SELECT (SELECT COUNT(*) FROM mac_group WHERE group_id=1), (SELECT COUNT(*) FROM mac_group), (SELECT COUNT(*) FROM mac_type), IFNULL((SELECT LENGTH(group_type) FROM mac_group WHERE group_id=1 LIMIT 1),0), IFNULL((SELECT LENGTH(group_popedom) FROM mac_group WHERE group_id=1 LIMIT 1),0)" 2>/dev/null)
  if [ -n "$Q" ]; then
    echo "SITE-GUARD-CHECK-DB $Q"
  else
    echo "SITE-GUARD-CHECK-DB-FAIL"
  fi
else
  echo "SITE-GUARD-CHECK-DB-NOMYSQL"
fi
if command -v curl >/dev/null 2>&1; then
  C=$(curl -s -m 4 -o /dev/null -w '%{http_code}' http://127.0.0.1:8091/index.php/user/index 2>/dev/null)
  echo "SITE-GUARD-CHECK-ROUTE ${C:-000}"
fi
echo "SITE-GUARD-CHECK-DONE"