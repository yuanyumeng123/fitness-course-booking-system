-- =====================================================================
-- 升级脚本：会员注册 + 管理员审核（已建库执行；新库直接跑 schema.sql 即可）
-- 内容：sys_user 增加 注册拒绝原因 / 拒绝时间 两列
-- 作者：龙泽浩 2023400755
-- =====================================================================
USE gym_booking;

ALTER TABLE sys_user
    ADD COLUMN reject_reason VARCHAR(200) DEFAULT NULL COMMENT '注册拒绝原因（仅注册审核拒绝时写入）' AFTER last_login,
    ADD COLUMN reject_time   DATETIME     DEFAULT NULL COMMENT '注册拒绝时间（逻辑删除保留期起点，超期物理删除）' AFTER reject_reason;
