-- =====================================================================
-- 增量迁移：会员注册调查问卷（15 题）
-- 用于已有 gym_booking 库，保留演示数据；全新库请直接执行 schema.sql
-- 作者：龙泽浩 2023400755
-- =====================================================================
USE gym_booking;

-- 1) member_preference 扩展 13 列（MySQL 8.0 不支持 IF NOT EXISTS，故直接 ADD）
ALTER TABLE member_preference
    ADD COLUMN intensity_value  DECIMAL(3,2)  DEFAULT NULL COMMENT 'A3 训练强度数值 0.30/0.60/1.00（喂 w1）' AFTER interest_weight,
    ADD COLUMN env_pref         VARCHAR(20)   DEFAULT NULL COMMENT 'A4 训练氛围 solo/coach/social（喂 w1）' AFTER intensity_value,
    ADD COLUMN body_parts       VARCHAR(120)  DEFAULT NULL COMMENT 'A5 改善部位，逗号分隔（话术）' AFTER env_pref,
    ADD COLUMN job_type         VARCHAR(20)   DEFAULT NULL COMMENT 'B1 职业 desk/stand/labor/free（喂 w2）' AFTER body_parts,
    ADD COLUMN frequency_value  DECIMAL(3,2)  DEFAULT NULL COMMENT 'B2 每周训练次数数值（喂 w2）' AFTER job_type,
    ADD COLUMN experience_value DECIMAL(3,2)  DEFAULT NULL COMMENT 'B3 健身经验数值（喂 w2）' AFTER frequency_value,
    ADD COLUMN habits           VARCHAR(120)  DEFAULT NULL COMMENT 'B4 习惯，逗号分隔（喂 w2）' AFTER experience_value,
    ADD COLUMN limitations      VARCHAR(120)  DEFAULT NULL COMMENT 'B5 身体限制，逗号分隔（含 cardio 触发硬排除）' AFTER habits,
    ADD COLUMN available_slots  VARCHAR(200)  DEFAULT NULL COMMENT 'C1 可到店时段编码，逗号分隔（喂 w3）' AFTER limitations,
    ADD COLUMN session_duration VARCHAR(20)   DEFAULT NULL COMMENT 'C2 单次时长 30-45/45-60/60-90（喂 w3）' AFTER available_slots,
    ADD COLUMN feedback_freq    VARCHAR(20)   DEFAULT NULL COMMENT 'C3 反馈频率 weekly/biweekly/monthly（话术）' AFTER session_duration,
    ADD COLUMN support_pref     VARCHAR(30)   DEFAULT NULL COMMENT 'D1 期望支持（话术）' AFTER feedback_freq,
    ADD COLUMN service_form     VARCHAR(30)   DEFAULT NULL COMMENT 'D2 服务形式（话术）' AFTER support_pref;

-- 2) 新建问卷答案表
CREATE TABLE IF NOT EXISTS questionnaire_answer (
    answer_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '答案ID',
    member_id     BIGINT       NOT NULL COMMENT '会员ID',
    question_code VARCHAR(10)  NOT NULL COMMENT '题目编码 A1..D2',
    answer_value  VARCHAR(200) NOT NULL COMMENT '原始答案值（数值题存 0.3/0.6/1.0，多选逗号分隔）',
    answer_label  VARCHAR(300) DEFAULT NULL COMMENT '答案中文标签（便于统计展示）',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (answer_id),
    UNIQUE KEY uk_member_question (member_id, question_code),
    KEY idx_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='注册调查问卷原始答案表（统计分析用）';
