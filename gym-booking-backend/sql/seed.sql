-- =====================================================================
-- 初始化数据（演示用模拟/脱敏数据，不含真实个人信息）
-- =====================================================================
USE gym_booking;

-- 角色
INSERT INTO sys_role (role_id, role_code, role_name, description) VALUES
 (1, 'MEMBER',      '会员',       '预约课程、签到、评价、查看推荐'),
 (2, 'COACH',       '教练',       '发布课程与时段、审核预约、核销签到、点评'),
 (3, 'TEACH_ADMIN', '教学管理人员', '课程与场地管理、统计报表、权重调优'),
 (4, 'SYS_ADMIN',   '系统管理员', '用户与权限、操作日志、系统配置');

-- 权限
INSERT INTO sys_permission (permission_id, perm_code, perm_name, perm_type, parent_id, path) VALUES
 (1, 'course:view',    '课程查看',   'API', 0, '/api/courses'),
 (2, 'course:add',     '课程新增',   'API', 3, '/api/admin/courses'),
 (3, 'course:manage',  '课程管理',   'MENU', 0, NULL),
 (4, 'schedule:add',   '时段配置',   'API', 3, '/api/coach/schedules'),
 (5, 'booking:create', '发起预约',   'API', 0, '/api/bookings'),
 (6, 'booking:audit',  '预约审核',   'API', 7, '/api/coach/bookings/audit'),
 (7, 'booking:manage', '预约管理',   'MENU', 0, NULL),
 (8, 'checkin:verify', '签到核销',   'API', 7, '/api/coach/checkin/verify'),
 (9, 'evaluation:add', '课程评价',   'API', 0, '/api/evaluations'),
 (10,'recommend:view', '查看推荐',   'API', 0, '/api/recommend/courses'),
 (11,'recommend:adjust','推荐权重调整','API', 12, '/api/admin/recommend/weights'),
 (12,'stats:view',     '统计管理',   'MENU', 0, NULL),
 (13,'log:view',       '操作日志',   'API', 12, '/api/admin/logs'),
 (14,'user:manage',    '用户管理',   'API', 12, '/api/admin/users');

-- 角色-权限
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
 (1,1),(1,5),(1,9),(1,10),
 (2,1),(2,4),(2,6),(2,8),
 (3,1),(3,2),(3,3),(3,6),(3,7),(3,8),(3,11),(3,12),(3,13),
 (4,1),(4,2),(4,3),(4,4),(4,5),(4,6),(4,7),(4,8),(4,9),(4,10),(4,11),(4,12),(4,13),(4,14);

-- 用户（密码统一为 123456，BCrypt 加密；演示数据，手机号已脱敏）
-- BCrypt('123456') = $2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C
INSERT INTO sys_user (user_id, username, password, real_name, phone, gender, user_type, status) VALUES
 (1,  'member01', '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '张会员', '138****0001', 1, 'MEMBER', 1),
 (2,  'member02', '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '李会员', '138****0002', 2, 'MEMBER', 1),
 (3,  'member03', '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '王会员', '138****0003', 1, 'MEMBER', 1),
 (4,  'member04', '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '赵会员', '138****0004', 2, 'MEMBER', 1),
 (5,  'member05', '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '陈会员', '138****0005', 1, 'MEMBER', 1),
 (10, 'coach01',  '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '刘教练', '139****0010', 1, 'COACH', 1),
 (11, 'coach02',  '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '孙教练', '139****0011', 2, 'COACH', 1),
 (12, 'coach03',  '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '周教练', '139****0012', 1, 'COACH', 1),
 (20, 'teach01',  '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '教学管理员', '137****0020', 2, 'TEACH_ADMIN', 1),
 (30, 'admin',    '$2a$10$pyA4.R7dE4x2jLcEauP.x.K0.A3FCi497m6EViQzE5DCva3Mccz3C', '系统管理员', '137****0030', 1, 'SYS_ADMIN', 1);

INSERT INTO sys_user_role (user_id, role_id) VALUES
 (1,1),(2,1),(3,1),(4,1),(5,1),
 (10,2),(11,2),(12,2),
 (20,3),(30,4);

-- 场地
INSERT INTO gym_venue (venue_id, venue_name, location, capacity, venue_type) VALUES
 (1, '一号团操厅', '体育馆一层东侧', 24, 'GROUP'),
 (2, '二号瑜伽室', '体育馆一层西侧', 16, 'YOGA'),
 (3, '力量训练区', '体育馆二层', 12, 'STRENGTH'),
 (4, '搏击教室',   '体育馆二层北侧', 14, 'BOXING');

-- 课程
INSERT INTO course (course_id, course_code, course_name, category, difficulty, duration, calorie, target_goal, coach_id, venue_id, capacity, price, description, rating_avg, rating_count, hot_score) VALUES
 (1, 'C2026001', '燃脂搏击操', '搏击', 2, 60, 520, '减脂', 10, 4, 14, 0.00, '高强度间歇搏击，快速提升心肺与爆发力', 4.80, 26, 88),
 (2, 'C2026002', '流瑜伽入门', '瑜伽', 1, 60, 220, '塑形', 11, 2, 16, 0.00, '呼吸与体式结合，改善柔韧与体态', 4.90, 41, 96),
 (3, 'C2026003', '核心力量塑形', '力量', 2, 45, 380, '增肌', 12, 3, 12, 0.00, '针对腹部与背部核心肌群的力量训练', 4.60, 19, 64),
 (4, 'C2026004', '动感单车', '有氧', 2, 45, 450, '减脂', 10, 1, 24, 0.00, '跟练式有氧骑行，节奏感强', 4.70, 33, 79),
 (5, 'C2026005', '普拉提康复', '拉伸', 1, 50, 180, '康复', 11, 2, 16, 0.00, '低强度核心稳定训练，适合久坐人群', 4.85, 22, 58),
 (6, 'C2026006', '增肌进阶训练', '力量', 3, 60, 420, '增肌', 12, 3, 12, 0.00, '自由重量复合动作，需有训练基础', 4.50, 12, 41),
 (7, 'C2026007', '晚间舒缓拉伸', '拉伸', 1, 40, 150, '减压', 11, 2, 16, 0.00, '睡前放松拉伸，缓解运动后酸痛', 4.75, 18, 46),
 (8, 'C2026008', 'HIIT 极速燃脂', '有氧', 3, 45, 580, '减脂', 10, 1, 24, 0.00, '20 分钟高强度间歇，短时高效', 4.65, 28, 72);

-- 开放时段（模拟：以脚本执行当天为基准，覆盖当天与未来 7 天）
SET @d = CURDATE();
INSERT INTO course_schedule (course_id, coach_id, venue_id, start_time, end_time, capacity, booked_count, booking_deadline, status)
SELECT 1, 10, 4, TIMESTAMP(@d, '19:00:00'), TIMESTAMP(@d, '20:00:00'), 14, 9,  DATE_SUB(TIMESTAMP(@d,'19:00:00'), INTERVAL 30 MINUTE), 1
UNION ALL SELECT 2, 11, 2, TIMESTAMP(@d, '18:30:00'), TIMESTAMP(@d, '19:30:00'), 16, 12, DATE_SUB(TIMESTAMP(@d,'18:30:00'), INTERVAL 30 MINUTE), 1
UNION ALL SELECT 3, 12, 3, TIMESTAMP(@d, '20:00:00'), TIMESTAMP(@d, '20:45:00'), 12, 5,  DATE_SUB(TIMESTAMP(@d,'20:00:00'), INTERVAL 30 MINUTE), 1
UNION ALL SELECT 4, 10, 1, TIMESTAMP(@d, '12:00:00'), TIMESTAMP(@d, '12:45:00'), 24, 18, DATE_SUB(TIMESTAMP(@d,'12:00:00'), INTERVAL 30 MINUTE), 1
UNION ALL SELECT 5, 11, 2, TIMESTAMP(@d, '10:00:00'), TIMESTAMP(@d, '10:50:00'), 16, 7,  DATE_SUB(TIMESTAMP(@d,'10:00:00'), INTERVAL 30 MINUTE), 1
UNION ALL SELECT 6, 12, 3, DATE_ADD(TIMESTAMP(@d,'18:00:00'), INTERVAL 1 DAY), DATE_ADD(TIMESTAMP(@d,'19:00:00'), INTERVAL 1 DAY), 12, 3, DATE_ADD(TIMESTAMP(@d,'17:30:00'), INTERVAL 1 DAY), 1
UNION ALL SELECT 7, 11, 2, DATE_ADD(TIMESTAMP(@d,'20:30:00'), INTERVAL 1 DAY), DATE_ADD(TIMESTAMP(@d,'21:10:00'), INTERVAL 1 DAY), 16, 6, DATE_ADD(TIMESTAMP(@d,'20:00:00'), INTERVAL 1 DAY), 1
UNION ALL SELECT 8, 10, 1, DATE_ADD(TIMESTAMP(@d,'07:30:00'), INTERVAL 1 DAY), DATE_ADD(TIMESTAMP(@d,'08:15:00'), INTERVAL 1 DAY), 24, 20, DATE_ADD(TIMESTAMP(@d,'07:00:00'), INTERVAL 1 DAY), 1
UNION ALL SELECT 2, 11, 2, DATE_ADD(TIMESTAMP(@d,'18:30:00'), INTERVAL 2 DAY), DATE_ADD(TIMESTAMP(@d,'19:30:00'), INTERVAL 2 DAY), 16, 4, DATE_ADD(TIMESTAMP(@d,'18:00:00'), INTERVAL 2 DAY), 1
UNION ALL SELECT 1, 10, 4, DATE_ADD(TIMESTAMP(@d,'19:00:00'), INTERVAL 2 DAY), DATE_ADD(TIMESTAMP(@d,'20:00:00'), INTERVAL 2 DAY), 14, 2, DATE_ADD(TIMESTAMP(@d,'18:30:00'), INTERVAL 2 DAY), 1
UNION ALL SELECT 5, 11, 2, DATE_ADD(TIMESTAMP(@d,'10:00:00'), INTERVAL 3 DAY), DATE_ADD(TIMESTAMP(@d,'10:50:00'), INTERVAL 3 DAY), 16, 1, DATE_ADD(TIMESTAMP(@d,'09:30:00'), INTERVAL 3 DAY), 1
UNION ALL SELECT 4, 10, 1, DATE_ADD(TIMESTAMP(@d,'12:00:00'), INTERVAL 3 DAY), DATE_ADD(TIMESTAMP(@d,'12:45:00'), INTERVAL 3 DAY), 24, 0, DATE_ADD(TIMESTAMP(@d,'11:30:00'), INTERVAL 3 DAY), 1;

-- 会员偏好（推荐特征来源）
INSERT INTO member_preference (member_id, goal, level, like_categories, prefer_time_slot, prefer_coach_id, calorie_pref) VALUES
 (1, '减脂', 2, '搏击,有氧', 'EVENING', 10, 'HIGH'),
 (2, '塑形', 1, '瑜伽,拉伸', 'AFTERNOON', 11, 'LOW'),
 (3, '增肌', 3, '力量', 'EVENING', 12, 'HIGH'),
 (4, '减压', 1, '拉伸,瑜伽', 'EVENING', 11, 'LOW'),
 (5, '减脂', 2, '有氧,力量', 'MORNING', 10, 'MID');

-- 推荐权重配置（v1 生效，v2 为人工调整版本示例）
INSERT INTO recommend_weight_config (config_name, w_preference, w_behavior, w_time, w_hot, w_coach, version, is_active, operator_id, remark) VALUES
 ('默认均衡配置', 0.30, 0.20, 0.20, 0.15, 0.15, 'v1', 1, 20, '初始版本：偏好优先，兼顾行为与时间'),
 ('偏好强化配置', 0.40, 0.20, 0.15, 0.10, 0.15, 'v2', 0, 20, '人工调整：提升偏好匹配权重，降低热度权重');

-- 示例预约（覆盖 待审核/已确认/已完成 状态，便于演示冲突校验与状态机）
INSERT INTO booking (booking_no, member_id, schedule_id, course_id, status, book_time, audit_time, auditor_id, audit_remark) VALUES
 ('BK20260000000001', 2, 2, 2, 'CONFIRMED', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 11, '同意'),
 ('BK20260000000002', 3, 3, 3, 'CONFIRMED', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 12, '同意'),
 ('BK20260000000003', 4, 5, 5, 'CONFIRMED', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 11, '同意'),
 ('BK20260000000004', 5, 4, 4, 'PENDING',   DATE_SUB(NOW(), INTERVAL 3 HOUR), NULL, NULL, NULL),
 ('BK20260000000005', 1, 1, 1, 'PENDING',   DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL, NULL, NULL);

-- 示例签到与学习记录（已完成闭环，便于统计与评价演示）
INSERT INTO checkin_record (booking_id, member_id, schedule_id, checkin_time, checkin_type, status) VALUES
 (1, 2, 2, DATE_SUB(NOW(), INTERVAL 1 DAY), 'SELF', 'ON_TIME'),
 (2, 3, 3, DATE_SUB(NOW(), INTERVAL 1 DAY), 'STAFF', 'LATE');

INSERT INTO learning_record (booking_id, member_id, course_id, actual_duration, calorie_burn, intensity, notes, coach_comment, complete_time) VALUES
 (1, 2, 2, 60, 210, 2, '第一次练流瑜伽，肩颈放松明显', '呼吸配合不错，继续保持', DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (2, 3, 3, 45, 400, 3, '核心力量偏弱，后段有点吃力', '建议增加平板支撑练习', DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO evaluation (booking_id, member_id, course_id, coach_id, score, coach_score, content, anonymous) VALUES
 (1, 2, 2, 11, 5, 5, '教练讲解细致，动作纠正很到位', 0),
 (2, 3, 3, 12, 4, 5, '课程强度合适，希望增加拉伸时间', 0);
