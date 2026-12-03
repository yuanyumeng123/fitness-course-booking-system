import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import * as Icons from '@element-plus/icons-vue'

// 主框架会按权限渲染菜单，这里隔离接口层，测试只关注"按权限集合过滤"的展示逻辑
vi.mock('@/api', () => ({
  changePassword: vi.fn(),
  login: vi.fn(),
  logout: vi.fn()
}))

import MainLayout from './MainLayout.vue'
import router from '@/router'

async function mountLayout(user, path) {
  localStorage.setItem('gym_token', 'tk-test')
  localStorage.setItem('gym_user', JSON.stringify(user))
  const pinia = createPinia()
  setActivePinia(pinia)

  await router.push(path)
  await router.isReady()

  const wrapper = mount(MainLayout, {
    global: {
      plugins: [pinia, router],
      components: { ...Icons },
      // 屏蔽路由视图与缓存，避免真正挂载业务页（业务页会在 onMounted 中发起请求）
      stubs: { RouterView: true, 'router-view': true, 'keep-alive': true }
    }
  })
  await flushPromises()
  return wrapper
}

const MEMBER = {
  userId: 1,
  username: 'member01',
  realName: '张会员',
  maskedPhone: '138****0001',
  userType: 'MEMBER',
  permissions: ['booking:create', 'evaluation:add', 'recommend:view']
}

const ADMIN = {
  userId: 30,
  username: 'admin',
  realName: '系统管理员',
  maskedPhone: '137****0030',
  userType: 'SYS_ADMIN',
  permissions: [
    'course:view', 'course:add', 'schedule:add', 'booking:create', 'booking:audit',
    'booking:manage', 'checkin:verify', 'evaluation:add', 'recommend:view',
    'recommend:adjust', 'stats:view', 'log:view', 'user:manage'
  ]
}

describe('MainLayout（按角色权限渲染菜单）', () => {
  it('会员仅看到会员侧菜单，展示层过滤掉管理/教练入口', async () => {
    const wrapper = await mountLayout(MEMBER, '/home')
    const text = wrapper.text()

    // 品牌与当前用户信息
    expect(text).toContain('健身课程预订系统')
    expect(text).toContain('张会员')
    expect(text).toContain('会员')

    // 会员可见菜单
    expect(text).toContain('推荐首页')
    expect(text).toContain('课程中心')
    expect(text).toContain('我的预约')
    expect(text).toContain('我的评价')
    expect(text).toContain('训练偏好')

    // 无权限的菜单不渲染
    expect(text).not.toContain('运营看板')
    expect(text).not.toContain('用户与权限')
    expect(text).not.toContain('操作日志')
    expect(text).not.toContain('推荐权重')
    expect(text).not.toContain('教练工作台')
  })

  it('系统管理员可见管理后台全部入口', async () => {
    const wrapper = await mountLayout(ADMIN, '/admin/dashboard')
    const text = wrapper.text()

    expect(text).toContain('系统管理员')
    expect(text).toContain('运营看板')
    expect(text).toContain('课程管理')
    expect(text).toContain('预约管理')
    expect(text).toContain('推荐权重')
    expect(text).toContain('操作日志')
    expect(text).toContain('用户与权限')

    // 分组标题随可见菜单出现
    expect(text).toContain('会员服务')
    expect(text).toContain('管理后台')
  })
})
