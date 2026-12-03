import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi } from '@/api'

// 容错读取：gym_user 若被写坏（非法 JSON），不能让 store 初始化抛错导致整个应用白屏，
// 清掉坏数据按未登录处理，用户重新登录即可自愈
function readStoredUser() {
  try {
    return JSON.parse(localStorage.getItem('gym_user') || 'null')
  } catch (e) {
    localStorage.removeItem('gym_user')
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('gym_token') || '',
    user: readStoredUser()
  }),

  getters: {
    permissions: (s) => (s.user && s.user.permissions) || [],
    userType: (s) => (s.user && s.user.userType) || '',
    isLogin: (s) => !!s.token
  },

  actions: {
    hasPerm(code) {
      if (!code) return true
      return this.permissions.includes(code)
    },

    hasAnyPerm(codes) {
      if (!codes || !codes.length) return true
      return codes.some((c) => this.permissions.includes(c))
    },

    async login(form) {
      const res = await loginApi(form)
      this.token = res.data.token
      this.user = res.data.user
      localStorage.setItem('gym_token', this.token)
      localStorage.setItem('gym_user', JSON.stringify(this.user))
      return this.user
    },

    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        // 退出接口失败不阻塞本地清理
      }
      this.clear()
    },

    clear() {
      this.token = ''
      this.user = null
      localStorage.removeItem('gym_token')
      localStorage.removeItem('gym_user')
    }
  }
})
