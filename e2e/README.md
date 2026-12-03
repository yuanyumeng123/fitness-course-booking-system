# 端到端接口测试（E2E）

本目录存放**接口端到端冒烟测试**脚本，用于验证「核心模块主要接口 + 典型异常流程」
在真实运行环境下的一致性，对应课题要求：

> 完成核心模块主要接口和典型异常流程测试。

## 文件说明

| 文件 | 作用 |
|---|---|
| `reset_db.py` | 把数据库重置到种子态（重放 `gym-booking-backend/sql/schema.sql` + `seed.sql`，**会 DROP DATABASE**） |
| `smoke_test.py` | 端到端接口冒烟测试，**108 项断言**，串行调用真实 HTTP 接口并直连数据库校验 |

## 覆盖范围（10 组）

1. 身份认证与角色权限（含未登录 / 非法 token / 横向越权）
2. 课程与时段组合分页查询
3. 多因素推荐与推荐依据（可解释性 / 人工调整反馈）
4. 预约申请 + 冲突校验（R1~R8）
5. 教练审核确认（仅本人所授课程）
6. 签到核销与学习记录
7. 评价提交与评分回流
8. 并发抢名额零超订（核心非功能指标实测）
9. 统计可视化与管理端
10. 数据库关联一致性校验

## 运行前置

1. 本机可执行 `mysql` 客户端；
2. 后端服务已启动（默认 `http://localhost:18080`）；
3. 数据库已重置为种子数据。

## 运行步骤

```bash
cd e2e

# 1) 重置数据库到种子态
python reset_db.py

# 2) 执行端到端冒烟测试
python smoke_test.py
```

退出码 `0` 表示全部通过；失败时脚本会打印失败清单并以 `1` 退出。

## 可配置项（环境变量）

| 变量 | 默认值 | 说明 |
|---|---|---|
| `GYM_BASE` | `http://localhost:18080` | 后端服务地址 |
| `GYM_PWD` | `123456` | 演示账号统一口令 |
| `GYM_DB_HOST` | `localhost` | MySQL 主机 |
| `GYM_DB_PORT` | `3306` | MySQL 端口 |
| `GYM_DB_USER` | `root` | MySQL 用户名 |
| `GYM_DB_PASSWORD` | `123456` | MySQL 口令 |
| `GYM_DB_NAME` | `gym_booking` | 数据库名 |

示例（数据库口令与默认不同时）：

```bat
REM Windows cmd：变量值两侧加引号，避免赋值带上尾随空格
set "GYM_DB_PASSWORD=yourpwd" && python reset_db.py && python smoke_test.py
```

```bash
# Linux / macOS
GYM_DB_PASSWORD=yourpwd python reset_db.py && GYM_DB_PASSWORD=yourpwd python smoke_test.py
```

> 脚本仅用于**测试/演示环境**：`reset_db.py` 会清空并重建 `gym_booking` 库，请勿对生产库执行。
