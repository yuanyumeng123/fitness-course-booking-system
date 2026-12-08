-- =====================================================================
-- 基于推荐算法的健身课程预订系统  数据库脚本
-- 对应文档：PRJ-2026-014 数据库设计说明书 （17 张表，含注册问卷答案表）
-- 作者：龙泽浩 2023400755    版本：v1.0
-- 说明：字符集统一 utf8mb4；逻辑删除字段 deleted（0 未删/1 已删）
-- =====================================================================

DROP DATABASE IF EXISTS gym_booking;
CREATE DATABASE gym_booking DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE gym_booking;

-- ---------------------------------------------------------------------
-- 一、RBAC 权限域（5 张）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    user_id      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username     VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password     VARCHAR(100) NOT NULL COMMENT '密码（BCrypt 加密存储）',
    real_name    VARCHAR(50)  DEFAULT NULL COMMENT '真实姓名',
    phone        VARCHAR(20)  DEFAULT NULL COMMENT '手机号（脱敏展示）',
    email        VARCHAR(80)  DEFAULT NULL COMMENT '邮箱',
    gender       TINYINT      DEFAULT 0 COMMENT '性别 0未知 1男 2女',
    avatar       VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
    user_type    VARCHAR(20)  NOT NULL DEFAULT 'MEMBER' COMMENT '用户类型 MEMBER/COACH/ADMIN',
    status       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0禁用（注册后待审核为 0）',
    last_login   DATETIME     DEFAULT NULL COMMENT '最后登录时间',
    reject_reason VARCHAR(200) DEFAULT NULL COMMENT '注册拒绝原因（仅注册审核拒绝时写入）',
    reject_time  DATETIME     DEFAULT NULL COMMENT '注册拒绝时间（逻辑删除保留期起点，超期物理删除）',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_username (username),
    KEY idx_user_type (user_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

DROP TABLE IF EXISTS sys_role;
CREATE TABLE sys_role (
    role_id     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    role_code   VARCHAR(30) NOT NULL COMMENT '角色编码 MEMBER/COACH/TEACH_ADMIN/SYS_ADMIN',
    role_name   VARCHAR(50) NOT NULL COMMENT '角色名称',
    description VARCHAR(200) DEFAULT NULL COMMENT '描述',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

DROP TABLE IF EXISTS sys_permission;
CREATE TABLE sys_permission (
    permission_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '权限ID',
    perm_code     VARCHAR(60)  NOT NULL COMMENT '权限编码 course:add / booking:audit ...',
    perm_name     VARCHAR(60)  NOT NULL COMMENT '权限名称',
    perm_type     VARCHAR(20)  NOT NULL DEFAULT 'API' COMMENT '类型 MENU/BUTTON/API',
    parent_id     BIGINT       NOT NULL DEFAULT 0 COMMENT '父级ID',
    path          VARCHAR(150) DEFAULT NULL COMMENT '访问路径',
    sort          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (permission_id),
    UNIQUE KEY uk_perm_code (perm_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

DROP TABLE IF EXISTS sys_user_role;
CREATE TABLE sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色关联表';

DROP TABLE IF EXISTS sys_role_permission;
CREATE TABLE sys_role_permission (
    id            BIGINT NOT NULL AUTO_INCREMENT,
    role_id       BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-权限关联表';

-- ---------------------------------------------------------------------
-- 二、业务主体域
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS gym_venue;
CREATE TABLE gym_venue (
    venue_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '场地ID',
    venue_name VARCHAR(60)  NOT NULL COMMENT '场地名称',
    location   VARCHAR(120) DEFAULT NULL COMMENT '位置描述',
    capacity   INT          NOT NULL DEFAULT 20 COMMENT '最大容纳人数',
    venue_type VARCHAR(30)  DEFAULT 'CLASSROOM' COMMENT '场地类型',
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1可用 0停用',
    remark     VARCHAR(200) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (venue_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健身场地表';

DROP TABLE IF EXISTS course;
CREATE TABLE course (
    course_id    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '课程ID',
    course_code  VARCHAR(30)   NOT NULL COMMENT '课程编号',
    course_name  VARCHAR(80)   NOT NULL COMMENT '课程名称',
    category     VARCHAR(30)   NOT NULL COMMENT '课程分类 力量/瑜伽/搏击/有氧/拉伸',
    difficulty   TINYINT       NOT NULL DEFAULT 2 COMMENT '难度 1入门 2进阶 3高级',
    duration     INT           NOT NULL DEFAULT 60 COMMENT '单次时长（分钟）',
    calorie      INT           DEFAULT 300 COMMENT '预计消耗热量（千卡）',
    target_goal  VARCHAR(60)   DEFAULT NULL COMMENT '适用目标 减脂/增肌/塑形/康复',
    coach_id     BIGINT        NOT NULL COMMENT '授课教练ID',
    venue_id     BIGINT        DEFAULT NULL COMMENT '默认场地ID',
    capacity     INT           NOT NULL DEFAULT 20 COMMENT '默认容量',
    price        DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '单次费用',
    cover_url    VARCHAR(255)  DEFAULT NULL COMMENT '封面图',
    description  VARCHAR(500)  DEFAULT NULL COMMENT '课程简介',
    rating_avg   DECIMAL(3,2)  NOT NULL DEFAULT 5.00 COMMENT '平均评分（评价回流更新）',
    rating_count INT           NOT NULL DEFAULT 0 COMMENT '评价人数',
    hot_score    INT           NOT NULL DEFAULT 0 COMMENT '热度（近30天预约数，推荐特征）',
    status       TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1上架 0下架',
    deleted      TINYINT       NOT NULL DEFAULT 0,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (course_id),
    UNIQUE KEY uk_course_code (course_code),
    KEY idx_coach (coach_id),
    KEY idx_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程表';

DROP TABLE IF EXISTS course_schedule;
CREATE TABLE course_schedule (
    schedule_id      BIGINT   NOT NULL AUTO_INCREMENT COMMENT '时段ID',
    course_id        BIGINT   NOT NULL COMMENT '课程ID',
    coach_id         BIGINT   NOT NULL COMMENT '教练ID（冗余，便于冲突校验）',
    venue_id         BIGINT   NOT NULL COMMENT '场地ID（冗余，便于冲突校验）',
    start_time       DATETIME NOT NULL COMMENT '开始时间',
    end_time         DATETIME NOT NULL COMMENT '结束时间',
    capacity         INT      NOT NULL DEFAULT 20 COMMENT '开放名额',
    booked_count     INT      NOT NULL DEFAULT 0 COMMENT '已预约人数',
    booking_deadline DATETIME DEFAULT NULL COMMENT '预约截止时间',
    status           TINYINT  NOT NULL DEFAULT 1 COMMENT '状态 1开放 0关闭 2已结束',
    remark           VARCHAR(200) DEFAULT NULL COMMENT '备注',
    version          INT      NOT NULL DEFAULT 0 COMMENT '乐观锁版本（防超订）',
    create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    -- 冲突校验兜底：应用层在排课前以 FOR UPDATE 锁定教练/场地锚点行串行化配置操作
    -- （防时间窗重叠竞态）；本唯一索引作为第二道防线，仅拦截「完全相同开始时间」的
    -- 同场地/同教练时段（关闭后置 NULL 不再占用）。
    active_venue_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN status = 1 THEN venue_id ELSE NULL END) STORED
        COMMENT '仅开放时段参与场地唯一约束',
    active_coach_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN status = 1 THEN coach_id  ELSE NULL END) STORED
        COMMENT '仅开放时段参与教练唯一约束',
    PRIMARY KEY (schedule_id),
    UNIQUE KEY uk_venue_slot (active_venue_id, start_time),
    UNIQUE KEY uk_coach_slot (active_coach_id, start_time),
    KEY idx_course (course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程开放时段表';

DROP TABLE IF EXISTS booking;
CREATE TABLE booking (
    booking_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '预约ID',
    booking_no   VARCHAR(32)  NOT NULL COMMENT '预约单号',
    member_id    BIGINT       NOT NULL COMMENT '会员ID',
    schedule_id  BIGINT       NOT NULL COMMENT '时段ID',
    course_id    BIGINT       NOT NULL COMMENT '课程ID（冗余，便于统计）',
    status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态 PENDING待审核 CONFIRMED已确认 REJECTED已驳回 CANCELLED已取消 FINISHED已完成 NOSHOW爽约',
    book_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    audit_time   DATETIME     DEFAULT NULL COMMENT '审核时间',
    auditor_id   BIGINT       DEFAULT NULL COMMENT '审核人ID',
    audit_remark VARCHAR(200) DEFAULT NULL COMMENT '审核意见',
    cancel_time  DATETIME     DEFAULT NULL COMMENT '取消时间',
    cancel_reason VARCHAR(200) DEFAULT NULL COMMENT '取消原因',
    remark       VARCHAR(200) DEFAULT NULL COMMENT '会员备注',
    deleted      TINYINT      NOT NULL DEFAULT 0,
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    -- 仅「有效预约」参与唯一约束：取消/驳回后释放名额，允许再次预约同一时段。
    -- MySQL 没有部分唯一索引，用生成列实现（NULL 不参与唯一性判断）。
    active_member_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN status IN ('PENDING','CONFIRMED','FINISHED') THEN member_id ELSE NULL END) STORED
        COMMENT '仅有效预约参与唯一约束，取消/驳回置 NULL',
    PRIMARY KEY (booking_id),
    UNIQUE KEY uk_no (booking_no),
    UNIQUE KEY uk_schedule_active_member (schedule_id, active_member_id),
    KEY idx_member (member_id, status),
    KEY idx_schedule (schedule_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约表';

DROP TABLE IF EXISTS checkin_record;
CREATE TABLE checkin_record (
    checkin_id   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '签到ID',
    booking_id   BIGINT      NOT NULL COMMENT '预约ID',
    member_id    BIGINT      NOT NULL COMMENT '会员ID',
    schedule_id  BIGINT      NOT NULL COMMENT '时段ID',
    checkin_time DATETIME    DEFAULT NULL COMMENT '签到时间',
    checkin_type VARCHAR(20) NOT NULL DEFAULT 'SELF' COMMENT '类型 SELF自助签到 STAFF教练核销 MAKEUP补签',
    operator_id  BIGINT      DEFAULT NULL COMMENT '操作人ID（核销/补签时）',
    device       VARCHAR(60) DEFAULT NULL COMMENT '签到设备/终端',
    status       VARCHAR(20) NOT NULL DEFAULT 'ON_TIME' COMMENT '状态 ON_TIME准时 LATE迟到 MAKEUP补签 ABSENT未到',
    remark       VARCHAR(200) DEFAULT NULL,
    create_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (checkin_id),
    UNIQUE KEY uk_booking (booking_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='签到核销记录表';

DROP TABLE IF EXISTS learning_record;
CREATE TABLE learning_record (
    record_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '学习记录ID',
    booking_id      BIGINT       NOT NULL COMMENT '预约ID（一致性主键，贯穿预约→签到→学习→评价）',
    member_id       BIGINT       NOT NULL COMMENT '会员ID',
    course_id       BIGINT       NOT NULL COMMENT '课程ID',
    actual_duration INT          DEFAULT NULL COMMENT '实际训练时长（分钟）',
    calorie_burn    INT          DEFAULT NULL COMMENT '实际消耗热量',
    intensity       TINYINT      DEFAULT 2 COMMENT '完成强度 1轻松 2适中 3吃力',
    notes           VARCHAR(500) DEFAULT NULL COMMENT '会员训练记录',
    coach_comment   VARCHAR(500) DEFAULT NULL COMMENT '教练点评',
    complete_time   DATETIME     DEFAULT NULL COMMENT '完成时间',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (record_id),
    UNIQUE KEY uk_booking (booking_id),
    KEY idx_member_course (member_id, course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学习记录表';

DROP TABLE IF EXISTS evaluation;
CREATE TABLE evaluation (
    evaluation_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '评价ID',
    booking_id    BIGINT       NOT NULL COMMENT '预约ID',
    member_id     BIGINT       NOT NULL COMMENT '会员ID',
    course_id     BIGINT       NOT NULL COMMENT '课程ID',
    coach_id      BIGINT       NOT NULL COMMENT '教练ID',
    score         TINYINT      NOT NULL COMMENT '课程评分 1-5',
    coach_score   TINYINT      DEFAULT NULL COMMENT '教练评分 1-5',
    content       VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
    anonymous     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否匿名 0否 1是',
    reply_content VARCHAR(500) DEFAULT NULL COMMENT '教练回复',
    reply_time    DATETIME     DEFAULT NULL COMMENT '回复时间',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0隐藏',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (evaluation_id),
    UNIQUE KEY uk_booking (booking_id),
    KEY idx_course (course_id),
    KEY idx_coach (coach_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务评价表';

-- ---------------------------------------------------------------------
-- 三、推荐智能域（3 张）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS member_preference;
CREATE TABLE member_preference (
    pref_id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '偏好ID',
    member_id       BIGINT       NOT NULL COMMENT '会员ID',
    goal            VARCHAR(30)  DEFAULT NULL COMMENT '健身目标 减脂/增肌/塑形/康复/减压',
    level           TINYINT      DEFAULT 1 COMMENT '运动水平 1入门 2进阶 3高级',
    like_categories VARCHAR(200) DEFAULT NULL COMMENT '偏好分类，逗号分隔，如 瑜伽,有氧',
    dislike_categories VARCHAR(200) DEFAULT NULL COMMENT '不喜欢的分类',
    prefer_time_slot VARCHAR(30) DEFAULT NULL COMMENT '偏好时段 MORNING/AFTERNOON/EVENING/WEEKEND',
    prefer_days     VARCHAR(60)  DEFAULT NULL COMMENT '偏好星期，如 MON,WED,FRI',
    prefer_coach_id BIGINT       DEFAULT NULL COMMENT '偏好教练ID',
    calorie_pref    VARCHAR(20)  DEFAULT NULL COMMENT '强度偏好 LOW/MID/HIGH（由问卷 A3 映射）',
    interest_weight DECIMAL(4,2) NOT NULL DEFAULT 1.00 COMMENT '偏好权重（人工调整用）',
    -- 注册问卷结构化字段（15 题，喂给 w1/w2/w3 与话术；数值题直接存数值）
    intensity_value  DECIMAL(3,2)  DEFAULT NULL COMMENT 'A3 训练强度数值 0.30/0.60/1.00（喂 w1）',
    env_pref         VARCHAR(20)   DEFAULT NULL COMMENT 'A4 训练氛围 solo/coach/social（喂 w1）',
    body_parts       VARCHAR(120)  DEFAULT NULL COMMENT 'A5 改善部位，逗号分隔（话术）',
    job_type         VARCHAR(20)   DEFAULT NULL COMMENT 'B1 职业 desk/stand/labor/free（喂 w2）',
    frequency_value  DECIMAL(3,2)  DEFAULT NULL COMMENT 'B2 每周训练次数数值 0.30/0.70/1.00（喂 w2）',
    experience_value DECIMAL(3,2)  DEFAULT NULL COMMENT 'B3 健身经验数值 0.20/0.50/0.80/1.00（喂 w2）',
    habits           VARCHAR(120)  DEFAULT NULL COMMENT 'B4 习惯，逗号分隔（喂 w2）',
    limitations      VARCHAR(120)  DEFAULT NULL COMMENT 'B5 身体限制，逗号分隔（含 cardio 触发高风险课程硬排除）',
    available_slots  VARCHAR(200)  DEFAULT NULL COMMENT 'C1 可到店时段编码，逗号分隔（喂 w3）',
    session_duration VARCHAR(20)   DEFAULT NULL COMMENT 'C2 单次时长 30-45/45-60/60-90（喂 w3）',
    feedback_freq    VARCHAR(20)   DEFAULT NULL COMMENT 'C3 反馈频率 weekly/biweekly/monthly（话术）',
    support_pref     VARCHAR(30)   DEFAULT NULL COMMENT 'D1 期望支持 guidance/diet/companion/data（话术）',
    service_form     VARCHAR(30)   DEFAULT NULL COMMENT 'D2 服务形式 private/smallGroup/self/none（话术）',
    -- 会员个性化推荐权重（注册问卷推导，五项之和恒为 1.00；为空则回退全局生效版本）
    personal_w_preference DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w1 偏好匹配',
    personal_w_behavior   DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w2 行为相似',
    personal_w_time       DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w3 时间吻合',
    personal_w_hot        DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w4 课程热度',
    personal_w_coach      DECIMAL(4,2) DEFAULT NULL COMMENT '个性化权重-w5 教练评分',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (pref_id),
    UNIQUE KEY uk_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员偏好表（推荐特征来源）';

DROP TABLE IF EXISTS questionnaire_answer;
CREATE TABLE questionnaire_answer (
    answer_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '答案ID',
    member_id     BIGINT       NOT NULL COMMENT '会员ID',
    question_code VARCHAR(10)  NOT NULL COMMENT '题目编码 A1..D2（不含被删的 D3）',
    answer_value  VARCHAR(200) NOT NULL COMMENT '原始答案值（数值题存 0.3/0.6/1.0，多选逗号分隔）',
    answer_label  VARCHAR(300) DEFAULT NULL COMMENT '答案中文标签（便于统计展示）',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (answer_id),
    UNIQUE KEY uk_member_question (member_id, question_code),
    KEY idx_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='注册调查问卷原始答案表（统计分析用）';

DROP TABLE IF EXISTS recommend_weight_config;
CREATE TABLE recommend_weight_config (
    config_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '配置ID',
    config_name   VARCHAR(60)  NOT NULL COMMENT '配置名称',
    w_preference  DECIMAL(4,2) NOT NULL DEFAULT 0.30 COMMENT '权重-偏好匹配',
    w_behavior    DECIMAL(4,2) NOT NULL DEFAULT 0.20 COMMENT '权重-行为相似',
    w_time        DECIMAL(4,2) NOT NULL DEFAULT 0.20 COMMENT '权重-时间吻合',
    w_hot         DECIMAL(4,2) NOT NULL DEFAULT 0.15 COMMENT '权重-课程热度',
    w_coach       DECIMAL(4,2) NOT NULL DEFAULT 0.15 COMMENT '权重-教练评分',
    version       VARCHAR(20)  NOT NULL DEFAULT 'v1' COMMENT '版本号（版本化，支持对比与回滚）',
    is_active     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否生效 1是 0否',
    operator_id   BIGINT       DEFAULT NULL COMMENT '调整人ID',
    remark        VARCHAR(200) DEFAULT NULL COMMENT '调整说明',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (config_id),
    KEY idx_active (is_active),
    KEY idx_version (version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推荐权重配置表（版本化，支持人工调整）';

DROP TABLE IF EXISTS recommend_log;
CREATE TABLE recommend_log (
    log_id        BIGINT        NOT NULL AUTO_INCREMENT COMMENT '推荐记录ID',
    member_id     BIGINT        NOT NULL COMMENT '会员ID',
    course_id     BIGINT        NOT NULL COMMENT '推荐课程ID',
    schedule_id   BIGINT        DEFAULT NULL COMMENT '推荐时段ID',
    score         DECIMAL(6,4)  NOT NULL COMMENT '综合推荐分',
    f_preference  DECIMAL(5,4)  DEFAULT 0 COMMENT '因素1-偏好匹配分',
    f_behavior    DECIMAL(5,4)  DEFAULT 0 COMMENT '因素2-行为相似分',
    f_time        DECIMAL(5,4)  DEFAULT 0 COMMENT '因素3-时间吻合分',
    f_hot         DECIMAL(5,4)  DEFAULT 0 COMMENT '因素4-课程热度分',
    f_coach       DECIMAL(5,4)  DEFAULT 0 COMMENT '因素5-教练评分分',
    reason        VARCHAR(500)  DEFAULT NULL COMMENT '推荐依据（可解释性文案）',
    algorithm_version VARCHAR(20) NOT NULL DEFAULT 'v1' COMMENT '算法/权重版本',
    adjusted      TINYINT       NOT NULL DEFAULT 0 COMMENT '是否经人工调整 0否 1是',
    feedback      VARCHAR(20)   DEFAULT NULL COMMENT '人工反馈 ADOPT/REJECT',
    recommend_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '推荐时间',
    PRIMARY KEY (log_id),
    KEY idx_member_time (member_id, recommend_time),
    KEY idx_course (course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推荐记录表（可解释性 + 人工调整追溯）';

-- ---------------------------------------------------------------------
-- 四、系统支撑域
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS sys_operation_log;
CREATE TABLE sys_operation_log (
    log_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    user_id       BIGINT       DEFAULT NULL COMMENT '操作人ID',
    username      VARCHAR(50)  DEFAULT NULL COMMENT '操作人账号',
    module        VARCHAR(50)  DEFAULT NULL COMMENT '业务模块',
    operation     VARCHAR(80)  DEFAULT NULL COMMENT '操作描述',
    method        VARCHAR(10)  DEFAULT NULL COMMENT 'HTTP方法',
    request_uri   VARCHAR(255) DEFAULT NULL COMMENT '请求地址',
    request_param VARCHAR(1000) DEFAULT NULL COMMENT '请求参数',
    result_status VARCHAR(20)  DEFAULT 'SUCCESS' COMMENT '结果 SUCCESS/FAIL',
    error_msg     VARCHAR(500) DEFAULT NULL COMMENT '异常信息',
    ip            VARCHAR(50)  DEFAULT NULL COMMENT '客户端IP',
    cost_ms       BIGINT       DEFAULT 0 COMMENT '耗时（毫秒）',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    KEY idx_user_time (user_id, create_time),
    KEY idx_module (module)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';
