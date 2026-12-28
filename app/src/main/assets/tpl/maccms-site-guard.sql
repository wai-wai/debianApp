-- AGENTOS-SITE-GUARD-SQL 2026122801
-- 本地影视站不需要会员体系；但 maccms 的 check_user_popedom() 在 mac_group 为空时
-- 会把所有游客挡在详情/分类页外，并自动跳到 /index.php/user/index（会员中心）。
-- 片库 SQL 导入会重建 maccms10，只保留 mac_admin，mac_group 可能为空；
-- 这里幂等补齐默认用户组并把 mac_type 的分类授权同步到全部用户组。
SET SESSION group_concat_max_len = 1048576;

INSERT INTO mac_group (group_id, group_name, group_status, group_type, group_popedom)
SELECT 1, '游客', 1, '', '{}'
WHERE NOT EXISTS (SELECT 1 FROM mac_group WHERE group_id = 1);

INSERT INTO mac_group (group_id, group_name, group_status, group_type, group_popedom)
SELECT 2, '默认会员', 1, '', '{}'
WHERE NOT EXISTS (SELECT 1 FROM mac_group WHERE group_id = 2);

INSERT INTO mac_group (group_id, group_name, group_status, group_type, group_popedom)
SELECT 3, 'VIP会员', 1, '', '{}'
WHERE NOT EXISTS (SELECT 1 FROM mac_group WHERE group_id = 3);

UPDATE mac_group
SET group_type = CONCAT(',', IFNULL((SELECT GROUP_CONCAT(type_id ORDER BY type_id) FROM mac_type), ''), ',');

UPDATE mac_group
SET group_popedom = CONCAT('{',
  IFNULL((SELECT GROUP_CONCAT(
      CONCAT('"', type_id, '":{"1":"1","2":"2","3":"3","4":"4","5":"5"}')
      ORDER BY type_id SEPARATOR ',') FROM mac_type), ''),
  '}');