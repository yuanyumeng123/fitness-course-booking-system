# 基于推荐算法的健身课程预订系统设计与实现

> 吉首大学 软件学院 软件工程 2023 级 · 毕业设计
> 作者：龙泽浩（2023400755）

## 配套文档

本毕业设计的 **36 份文档**（含毕业论文本体与 35 份软件工程文档：立项→需求→设计→测试→验收）**统一存放于**：

```
C:\Users\愿与梦\Desktop\7.6-11.10\毕业设计\文档\
```

文档清单：
- **毕业论文.docx** —— 论文本体（基于推荐算法的健身课程预订系统设计与实现）
- 项目建议书（001）、可行性分析（002）、SRS（008）、原型（009）、用例（010）、业务流程图（011）
- 概要/详细/数据库/接口/UI 设计（012~016）
- 部署与编码规范（017~019）、代码审查与变更日志（020~021）
- 测试计划/用例/缺陷/报告/专项（022~026）
- 用户手册与运维手册（027~031）
- 周报会议验收与总结（032~036）

完整清单与索引见 [`docs/README.md`](./docs/README.md)。

---

面向健身房场景的课程预订平台。围绕「资源发布 → 时段查询 → 预约申请 → 冲突校验 → 审核确认 → 服务核销 → 评价统计」的完整业务闭环，以**多因素加权推荐**为核心智能功能，为会员推荐合适的课程，并向教练与教学管理人员提供预约审核、签到核销与运营统计能力。

---

## 一、代码组织

前后端分离，各自按**功能**划分模块 —— 一个功能对应一个模块，模块职责单一、依赖单向。

```
基于推荐算法的健身课程预订系统设计与实现/
├── gym-booking-backend/        # 后端：Maven 多模块工程（13 个模块）
├── gym-booking-frontend/       # 前端：Vue 3 工程（10 个功能模块）
└── e2e/                        # 端到端接口测试脚本（重置数据库 + 108 项断言）
```

### 1. 后端模块划分（gym-booking-backend）

父工程 `gym-booking-backend`（packaging = pom）聚合 13 个功能模块，模块间依赖在各自 `pom.xml` 中显式声明，**编译期强制约束模块边界**（引用了别的模块却没声明依赖 = 编译失败）。

| 模块 | 功能 | 主要内容 | 依赖 |
|---|---|---|---|
| `gym-common` | 通用基础设施 | 统一响应体、错误码字典、分页封装、全局异常处理、业务枚举、JWT 与 BCrypt 工具、登录上下文、RBAC 鉴权注解与拦截器、操作日志注解、MyBatis-Plus 与 Redis 全局配置 | — |
| `gym-domain` | 领域模型与数据访问 | 16 张表的实体映射、MyBatis-Plus Mapper、请求 DTO 与视图 VO、名称缓存与视图装配组件 | gym-common |
| `gym-auth` | 身份认证与授权 | 登录登出、JWT 签发与校验、当前用户信息、修改口令、权限集合下发、登出/改密后令牌立即失效 | gym-common, gym-domain |
| `gym-course` | 课程与场馆 | 课程建档与上下架、场馆资源、课程组合条件分页查询、详情与时段检索 | gym-common, gym-domain |
| `gym-schedule` | 排课与时段 | 开放时段增删改、排课冲突规则引擎（R1 场地 / R2 教练 / R5 开放与截止）、预约前预检、我的排期 | gym-common, gym-domain, gym-course |
| `gym-booking` | 预约与审核 | 预约提交与取消、会员侧规则校验（R3 会员时间 / R4 名额 / R6 每日上限 / R7 重复 / R8 取消频次）、审核通过驳回、待审计数 | gym-common, gym-domain, gym-schedule |
| `gym-checkin` | 签到核销 | 会员自助签到、教练扫码核销、异常人工补签、签到记录、训练点评、学习记录沉淀 | gym-common, gym-domain, gym-booking |
| `gym-evaluation` | 评价与互动 | 课后评价提交、评价列表查询、教练回复、待回复列表 | gym-common, gym-domain, gym-booking |
| `gym-recommend` | 智能推荐 | 多因素加权推荐引擎（偏好匹配 / 行为相似 / 时间吻合 / 课程热度 / 教练评分）、推荐依据解释、反馈采集、权重版本化管理与切换 | gym-common, gym-domain |
| `gym-stats` | 统计分析 | 运营概览看板、利用率多维统计（课程 / 教练 / 场地）、预约趋势、分类与评分分布、教练工作台数据 | gym-common, gym-domain |
| `gym-member` | 会员服务 | 训练偏好维护与画像完善度、会员个人运动数据 | gym-common, gym-domain, gym-stats |
| `gym-admin` | 系统管理 | 用户组合查询与手机号脱敏、角色权限矩阵、用户启停用与口令重置、操作日志查询 | gym-common, gym-domain |
| `gym-boot` | 启动装配 | Spring Boot 启动类、全局配置、打包入口、单元测试 | 全部模块 |

模块依赖层次（单向、无循环）：

```
gym-common ─→ gym-domain ─┬─→ gym-auth
                          ├─→ gym-course ─→ gym-schedule ─→ gym-booking ─┬─→ gym-checkin
                          │                                              └─→ gym-evaluation
                          ├─→ gym-recommend
                          ├─→ gym-stats ─→ gym-member
                          └─→ gym-admin
                                   ↓
                                gym-boot（装配全部）
```

数据访问层单列 `gym-domain`，避免各业务模块互相直连对方的数据表造成循环依赖；业务模块之间只通过上层模块的 Service 交互。

### 2. 前端模块划分（gym-booking-frontend）

```
src/
├── main.js / App.vue
├── api/index.js                # 接口聚合出口（页面统一 `from '@/api'` 取用）
├── router/index.js             # 路由与展示层权限守卫
├── shared/                     # 横切公共层
│   ├── request.js              # axios 封装：注入 token、统一解包 Result<T>
│   ├── store/user.js           # Pinia：登录态与权限集合
│   ├── utils/format.js         # 格式化与业务字典
│   ├── styles/index.css
│   └── layout/MainLayout.vue   # 主框架：侧边菜单 + 顶栏
└── modules/                    # 业务功能模块（与后端模块对应）
    ├── auth/          登录登出、修改口令
    ├── course/        课程检索与详情、开放时段
    ├── schedule/      教练排期与时段管理
    ├── booking/       预约、预检、审核、管理端预约
    ├── checkin/       签到核销与学习记录
    ├── evaluation/    评价与回复
    ├── recommend/     推荐首页与权重调优
    ├── member/        训练偏好与个人数据
    ├── stats/         运营看板与教练工作台
    └── system/        课程管理、操作日志、用户与权限
```

每个模块内含 `api.js`（该功能的接口定义）与 `views/`（该功能的页面），共 19 个页面。

---

## 二、技术栈

| 层次 | 技术 |
|---|---|
| 前端 | Vue 3（组合式 API）、Element Plus、Vite 5、Pinia、Vue Router 4、ECharts 5、Axios、Vitest（测试） |
| 后端 | Spring Boot 3.2.5、Java 17、MyBatis-Plus 3.5.5、JWT（HS512）、BCrypt、Spring Doc OpenAPI |
| 数据库 | MySQL 8（16 张表，utf8mb4）、Redis（可选，未部署时自动降级） |
| 构建 | Maven 3.9（多模块）、npm / Vite |

---

## 三、运行方式

### 1. 准备数据库

```bash
mysql -uroot -p < sql/schema.sql   # 建库建表（16 张）
mysql -uroot -p < sql/seed.sql     # 初始化演示数据
```

脚本位于 `gym-booking-backend/sql/`。演示数据为模拟/脱敏数据，手机号已脱敏。

### 2. 启动后端

```bash
cd gym-booking-backend

# 打包（会在 gym-boot/target/gym-booking-backend.jar 产出可执行 jar）
mvn clean package

# 启动（8080 若被占用可换端口）
java -jar gym-boot/target/gym-booking-backend.jar --server.port=18080
```

数据库口令与 JWT 密钥通过环境变量覆盖（数据库默认 `root / 123456`）：

```bash
GYM_DB_PASSWORD=你的口令 GYM_JWT_SECRET=至少32位随机字符串 java -jar gym-boot/target/gym-booking-backend.jar
```

> 未配置 `GYM_JWT_SECRET` 时启动会自动生成随机密钥（重启后需重新登录），仓库不保存固定密钥。

接口文档：<http://localhost:18080/doc.html>

### 3. 启动前端

```bash
cd gym-booking-frontend
npm install
npm run dev        # 开发模式，默认 http://localhost:5173
npm run build      # 生产构建，产物在 dist/
```

开发态由 Vite 代理把 `/api` 转发到 `http://localhost:18080`（见 `vite.config.js`）。

### 4. 演示账号

口令统一为 `123456`。

| 角色 | 账号 | 说明 |
|---|---|---|
| 会员 | member01 ~ member05 | 课程浏览、推荐、预约、签到、评价 |
| 教练 | coach01 ~ coach03 | 排期管理、预约审核、签到核销、评价回复 |
| 教学管理人员 | teach01 | 运营统计、权重调优 |
| 系统管理员 | admin | 用户与权限管理、操作日志 |

### 5. 运行测试（可选）

```bash
# 后端单元测试
cd gym-booking-backend && mvn test

# 后端推荐引擎集成测试（需真实 MySQL；默认不执行，避免无库环境构建失败）
mvn -pl gym-boot test -Dgym.it=true -Dtest=RecommendIntegrationTest

# 前端单元 / 组件测试（首次需 npm install 拉取 vitest 等测试依赖）
cd gym-booking-frontend && npm install && npm run test

# 接口端到端冒烟测试（需后端已启动 + 可执行 mysql 客户端）
cd e2e && python reset_db.py && python smoke_test.py
```

---

## 四、核心功能说明

### 多因素加权推荐

推荐得分为五项特征加权求和，权重版本化保存在 `recommend_weight_config` 表中，支持新增版本、切换生效、回溯对比：

```
Score = 偏好匹配 × w1 + 行为相似 × w2 + 时间吻合 × w3 + 课程热度 × w4 + 教练评分 × w5
```

约束：五项权重之和必须等于 1.0（误差 0.0001），否则接口返回 `3051` 拒绝保存。

推荐结果不只有列表，还返回**中文推荐依据**与五因素得分明细；会员可对推荐结果反馈"采纳 / 不感兴趣"，反馈写入 `recommend_log`，支持人工调整算法权重后再看推荐变化。

### 预约冲突检测规则

| 编号 | 规则 | 校验时机 |
|---|---|---|
| R1 | 场地占用冲突 | 教练排课时 |
| R2 | 教练时间冲突 | 教练排课时 |
| R3 | 会员时间冲突 | 提交预约时 |
| R4 | 时段名额已满 | 提交预约时（并做原子占位） |
| R5 | 时段未开放或超过预约截止 | 提交预约时 |
| R6 | 会员每日预约上限 | 提交预约时 |
| R7 | 同一时段重复预约 | 提交预约时 |
| R8 | 本周取消次数超限 | 提交预约时 |

其中 R4 采用「先校验、再 `UPDATE ... WHERE booked_count < capacity` 原子占位」的方式，实测 5 人并发抢 3 个名额时恰好 3 人成功、2 人收到名额已满，库中 `booked_count` 恰为 3，**无超订**。

### 预约状态机

```
PENDING（待审核）──┬─→ CONFIRMED（已确认）──┬─→ FINISHED（已完成）
                  │                        ├─→ CANCELLED（已取消）
                  └─→ REJECTED（已驳回）    └─→ NOSHOW（爽约）
```

仅「待审核 / 已确认 / 已完成」占用名额，取消或驳回后名额释放、允许重新预约同一时段。

---

## 五、测试

| 层次 | 内容 | 结果 | 入口 |
|---|---|---|---|
| 单元测试 | 状态机流转、口令加密、权重校验、冲突规则、推荐引擎（相关性 / 覆盖率 / 边界条件） | 38 项（`mvn test`） | `gym-boot/src/test/` |
| 集成测试 | 多因素推荐跑在真实 MySQL 上（分值有序、依据非空、留痕入库） | 需显式开启：`mvn -pl gym-boot test -Dgym.it=true` | `RecommendIntegrationTest` |
| 接口端到端 | 认证与越权、组合分页、推荐依据、冲突校验、审核状态机、签到核销、评价回流、并发零超订、统计可视化、库表关联一致性 | 108 项断言 | `e2e/smoke_test.py` |
| 前端单元/组件测试 | 格式化与业务字典、登录态与权限、主框架按角色渲染菜单 | `npm run test`（Vitest） | `*.spec.js` |

端到端脚本会先把数据库重置到种子态（`e2e/reset_db.py`）再串行验证，结论可复现；运行方式见 [`e2e/README.md`](./e2e/README.md)。

---

## 六、安全设计要点

- **口令**：BCrypt 加盐哈希存储，不落明文；重置口令校验强度（8~32 位且含字母与数字）。
- **认证**：JWT（HS512）无状态认证，令牌内嵌角色与权限集合；配合 Redis 登录态白名单实现**主动失效**——登出、修改口令、被禁用或角色变更后旧令牌立即失效（Redis 未部署时自动跳过该校验）。
- **授权**：`@RequiresPerm("权限码")` 注解 + 拦截器统一鉴权，RBAC 五表模型（用户 / 角色 / 权限 / 用户角色 / 角色权限），前端菜单仅为展示层过滤。
- **横向越权防护**：会员只能操作本人预约；教练只能审核与核销本人所授课程的预约，且时段增删改需校验归属。
- **并发一致性**：预约状态流转采用 CAS 条件更新（取消 / 审核 / 爽约 / 核销），并发下名额不重复释放；排课表以「生成列 + 部分唯一索引」兜底场地/教练冲突，杜绝竞态漏检。
- **跨域**：来源白名单（`gym.cors.allowed-origins`）+ 携带凭证，不使用通配来源。
- **数据脱敏**：手机号在列表接口中按最小必要原则脱敏返回。
- **审计**：关键操作经 `@OperationLog` 切面落 `sys_operation_log` 表，可查询追溯。
