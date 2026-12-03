import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

// 隔离网络层：登录态 store 只关心「拿到响应后如何落库与鉴权」
vi.mock('@/api', () => ({
  login: vi.fn(async () => ({
    data: {
      token: 'tk-123',
      user: {
        userId: 1,
        username: 'member01',
        realName: '张会员',
        permissions: ['booking:create', 'recommend:view']
      }
    }
  })),
  logout: vi.fn(async () => ({ code: 0 }))
}))

import * as api from '@/api'
import { useUserStore } from './user'

describe('user store（登录态与展示层权限）', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('初始状态为未登录、无权限', () => {
    const store = useUserStore()
    expect(store.isLogin).toBe(false)
    expect(store.user).toBeNull()
    expect(store.permissions).toEqual([])
    expect(store.userType).toBe('')
  })

  it('登录成功后写入 token 与用户，并持久化到 localStorage', async () => {
    const store = useUserStore()
    const user = await store.login({ username: 'member01', password: '123456' })

    expect(api.login).toHaveBeenCalledTimes(1)
    expect(store.isLogin).toBe(true)
    expect(user.username).toBe('member01')
    expect(localStorage.getItem('gym_token')).toBe('tk-123')
    expect(JSON.parse(localStorage.getItem('gym_user')).realName).toBe('张会员')
  })

  it('hasPerm / hasAnyPerm 依据后端下发的权限集合判断', async () => {
    const store = useUserStore()
    await store.login({})
    expect(store.hasPerm('booking:create')).toBe(true)
    expect(store.hasPerm('log:view')).toBe(false)
    // 未声明权限码时视为放行（页面不设限）
    expect(store.hasPerm('')).toBe(true)
    expect(store.hasAnyPerm(['log:view', 'recommend:view'])).toBe(true)
    expect(store.hasAnyPerm(['log:view', 'user:manage'])).toBe(false)
    expect(store.hasAnyPerm([])).toBe(true)
  })

  it('logout 清理登录态与本地存储（接口失败也不阻塞本地清理）', async () => {
    const store = useUserStore()
    await store.login({})
    api.logout.mockRejectedValueOnce(new Error('network down'))

    await store.logout()

    expect(store.isLogin).toBe(false)
    expect(store.user).toBeNull()
    expect(localStorage.getItem('gym_token')).toBeNull()
    expect(localStorage.getItem('gym_user')).toBeNull()
  })

  it('本地用户 JSON 损坏时不抛异常，按未登录处理并清掉坏数据', () => {
    localStorage.setItem('gym_token', 'stale')
    localStorage.setItem('gym_user', '{bad json')
    setActivePinia(createPinia())

    const store = useUserStore()

    expect(store.user).toBeNull()
    expect(localStorage.getItem('gym_user')).toBeNull()
  })
})
