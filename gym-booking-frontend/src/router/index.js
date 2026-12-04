import { createRouter, createWebHashHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/shared/store/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/modules/auth/views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/modules/auth/views/Register.vue'),
    meta: { title: '会员注册', public: true }
  },
  {
    path: '/',
    component: () => import('@/shared/layout/MainLayout.vue'),
    redirect: '/home',
    children: [
      /* --- 会员端 --- */
      { path: 'home', name: 'Home', component: () => import('@/modules/recommend/views/Home.vue'),
        meta: { title: '推荐首页', icon: 'Star', perm: 'booking:create' } },
      { path: 'courses', name: 'Courses', component: () => import('@/modules/course/views/Courses.vue'),
        meta: { title: '课程中心', icon: 'Notebook' } },
      { path: 'courses/:id', name: 'CourseDetail', component: () => import('@/modules/course/views/CourseDetail.vue'),
        meta: { title: '课程详情', hidden: true } },
      { path: 'my-bookings', name: 'MyBookings', component: () => import('@/modules/booking/views/MyBookings.vue'),
        meta: { title: '我的预约', icon: 'Tickets', perm: 'booking:create' } },
      { path: 'my-checkin', name: 'MyCheckin', component: () => import('@/modules/checkin/views/MyCheckin.vue'),
        meta: { title: '签到与学习', icon: 'AlarmClock', perm: 'booking:create' } },
      { path: 'my-evaluations', name: 'MyEvaluations', component: () => import('@/modules/evaluation/views/MyEvaluations.vue'),
        meta: { title: '我的评价', icon: 'ChatDotRound', perm: 'evaluation:add' } },
      { path: 'preference', name: 'Preference', component: () => import('@/modules/member/views/Preference.vue'),
        meta: { title: '训练偏好', icon: 'Setting', perm: 'recommend:view' } },

      /* --- 教练端 --- */
      { path: 'coach/workbench', name: 'CoachWorkbench', component: () => import('@/modules/stats/views/Workbench.vue'),
        meta: { title: '教练工作台', icon: 'DataBoard', perm: 'schedule:add' } },
      { path: 'coach/schedules', name: 'CoachSchedules', component: () => import('@/modules/schedule/views/Schedules.vue'),
        meta: { title: '排期管理', icon: 'Calendar', perm: 'schedule:add' } },
      { path: 'coach/audit', name: 'CoachAudit', component: () => import('@/modules/booking/views/CoachAudit.vue'),
        meta: { title: '预约审核', icon: 'Checked', perm: 'booking:audit' } },
      { path: 'coach/checkin', name: 'CoachCheckin', component: () => import('@/modules/checkin/views/CoachCheckin.vue'),
        meta: { title: '签到核销', icon: 'Select', perm: 'checkin:verify' } },
      { path: 'coach/evaluations', name: 'CoachEvaluations', component: () => import('@/modules/evaluation/views/CoachEvaluations.vue'),
        meta: { title: '评价回复', icon: 'Comment', perm: 'checkin:verify' } },

      /* --- 管理端 --- */
      { path: 'admin/dashboard', name: 'AdminDashboard', component: () => import('@/modules/stats/views/Dashboard.vue'),
        meta: { title: '运营看板', icon: 'TrendCharts', perm: 'stats:view' } },
      { path: 'admin/courses', name: 'AdminCourses', component: () => import('@/modules/system/views/AdminCourses.vue'),
        meta: { title: '课程管理', icon: 'Management', perm: 'course:add' } },
      { path: 'admin/bookings', name: 'AdminBookings', component: () => import('@/modules/booking/views/AdminBookings.vue'),
        meta: { title: '预约管理', icon: 'List', perm: 'booking:manage' } },
      { path: 'admin/weights', name: 'AdminWeights', component: () => import('@/modules/recommend/views/Weights.vue'),
        meta: { title: '推荐权重', icon: 'MagicStick', perm: 'recommend:adjust' } },
      { path: 'admin/logs', name: 'AdminLogs', component: () => import('@/modules/system/views/Logs.vue'),
        meta: { title: '操作日志', icon: 'Document', perm: 'log:view' } },
      { path: 'admin/users', name: 'AdminUsers', component: () => import('@/modules/system/views/Users.vue'),
        meta: { title: '用户与权限', icon: 'User', perm: 'user:manage' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/home' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const store = useUserStore()

  if (to.meta.public) {
    if (store.isLogin && to.path === '/login') {
      next(firstAllowedPath(store))
      return
    }
    next()
    return
  }

  if (!store.isLogin) {
    ElMessage.warning('请先登录')
    next('/login')
    return
  }

  // 前端做展示层权限过滤；真正的鉴权以后端返回码为准
  if (to.meta.perm && !store.hasPerm(to.meta.perm)) {
    const first = firstAllowedPath(store)
    // 默认落地页/根路径：静默导向本角色的可用首页，不弹报错
    if (to.path === '/home' || to.path === '/') {
      next(first)
      return
    }
    ElMessage.error('当前角色无权限访问：' + to.meta.title)
    next(first === to.path ? '/login' : first)
    return
  }

  next()
})

/**
 * 按角色找登录后的落地页：
 * 会员 → 推荐首页；教练 → 教练工作台；教学/系统管理员 → 运营看板
 */
export function firstAllowedPath(store) {
  const prefer = [
    ['booking:create', '/home'],
    ['schedule:add', '/coach/workbench'],
    ['stats:view', '/admin/dashboard']
  ]
  for (const [perm, path] of prefer) {
    if (store.hasPerm(perm)) return path
  }
  const list = routes.find((r) => r.path === '/')?.children || []
  for (const r of list) {
    if (r.meta.hidden) continue
    if (!r.meta.perm || store.hasPerm(r.meta.perm)) {
      return '/' + r.path
    }
  }
  return '/home'
}

export default router
