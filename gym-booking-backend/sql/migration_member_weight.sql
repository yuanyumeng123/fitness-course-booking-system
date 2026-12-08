-- =====================================================================
-- 增量迁移：会员个性化推荐权重（注册问卷推导）
-- 用于已有 gym_booking 库；全新库直接执行 schema.sql（已含这 5 列）
-- 作者：龙泽浩 2023400755
-- =====================================================================
USE gym_booking;

-- member_preference 扩展 5 列（MySQL 8.0 不支持 IF NOT EXISTS，故直接 ADD）
ALTER TABLE member_preference
    ADD COLUMN personal_w_preference DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w1 偏好匹配' AFTER service_form,
    ADD COLUMN personal_w_behavior   DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w2 行为相似' AFTER personal_w_preference,
    ADD COLUMN personal_w_time       DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w3 时间吻合' AFTER personal_w_behavior,
    ADD COLUMN personal_w_hot        DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w4 课程热度' AFTER personal_w_time,
    ADD COLUMN personal_w_coach      DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w5 教练评分' AFTER personal_w_hot;
