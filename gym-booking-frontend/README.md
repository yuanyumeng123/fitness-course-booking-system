# 健身课程预订系统 · 前端

基于推荐算法的健身课程预订系统 —— 前端工程（Vue 3 + Element Plus + Vite + ECharts）。

## 启动

```bash
# 1. 先启动后端（默认 18080 端口）
cd ../gym-booking-backend
java -jar target/gym-booking-backend-1.0.0.jar --server.port=18080

# 2. 启动前端
npm install
npm run dev      # http://localhost:5173
```

后端地址在 `vite.config.js` 的 `server.proxy` 中配置，开发态通过代理转发 `/api`。

## 演示账号

| 角色 | 账号 | 密码 | 入口菜单 |
|---|---|---|---|
| 会员 | member01 ~ member05 | 123456 | 推荐首页 / 课程中心 / 我的预约 / 签到与学习 / 我的评价 / 训练偏好 |
| 教练 | coach01 ~ coach03 | 123456 | 教练工作台 / 排期管理 / 预约审核 / 签到核销 / 评价回复 |
| 教学管理人员 | teach01 | 123456 | 运营看板 / 课程管理 / 预约管理 / 推荐权重 / 操作日志 |
| 系统管理员 | admin | 123456 | 上述全部 + 用户权限 |

菜单与按钮均按后端下发的 `permissions` 动态渲染，前端做展示层过滤，真正的鉴权在后端。

## 目录结构

```
src/
├── api/          接口封装（统一错误处理与 token 注入）
├── layout/       主框架（侧边菜单 + 顶栏）
├── router/       路由与权限守卫
├── store/        Pinia 状态（登录用户、权限）
├── utils/        时间/难度等格式化
└── views/        页面
    ├── Login.vue
    ├── member/   会员端 7 个页面
    ├── coach/    教练端 5 个页面
    └── admin/    管理端 6 个页面
```
