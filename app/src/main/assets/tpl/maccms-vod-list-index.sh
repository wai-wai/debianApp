#!/bin/sh
# AGENTOS-VOD-LIST-INDEX v1
# 给片库分页补索引：分类顶级(type_id_1) / 子分类(type_id) / 全部片库 都按 vod_time 倒序取前 N 条。
M="mariadb -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N"
has() {
  timeout 20 $M -e "select 1 from information_schema.statistics where table_schema='maccms10' and table_name='mac_vod' and index_name='$1' limit 1" 2>/dev/null | grep -q 1
}
ALT=""
for pair in "idx_st_t1_time:vod_status,type_id_1,vod_time" "idx_st_t_time:vod_status,type_id,vod_time" "idx_st_fast_time:vod_status,vod_time"; do
  name=${pair%%:*}; cols=${pair#*:}
  if has "$name"; then continue; fi
  ALT="$ALT, ADD INDEX $name ($cols)"
done
if [ -n "$ALT" ]; then
  SQL="ALTER TABLE mac_vod ${ALT#, }"
  timeout 300 $M -e "$SQL" 2>/dev/null || echo "VOD-INDEX-ALTER-FAIL"
fi
if has idx_st_t1_time && has idx_st_t_time && has idx_st_fast_time; then
  echo "VOD-INDEX-OK"
else
  echo "VOD-INDEX-MISSING"
fi