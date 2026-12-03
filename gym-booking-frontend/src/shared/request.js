import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/shared/store/user'

const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截：注入登录凭证
service.interceptors.request.use((config) => {
  const token = localStorage.getItem('gym_token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

// lastKickAt：登出踢出去重时间戳，避免并发请求同时失效时重复弹窗/跳转
let lastKickAt = 0

/**
 * 清空登录态并跳转登录页（业务码 2001/2004 与 HTTP 401 共用）。
 * 说明：不静态 import router —— request → router → store → api → request
 * 会形成模块循环依赖，此处改为运行时动态加载以打破初始化环。
 */
async function kickToLogin(message) {
  useUserStore().clear()
  const { default: router } = await import('@/router')
  if (router.currentRoute.value.path !== '/login' && Date.now() - lastKickAt > 2000) {
    lastKickAt = Date.now()
    ElMessage.error(message || '登录已过期，请重新登录')
    router.push('/login')
  }
}

// 响应拦截：统一解包与错误提示
service.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 0) {
        return res
      }
      // 2001 未登录 / 2004 凭证无效：同步清空 Pinia 与本地登录态并回到登录页。
      // 必须清理 store（仅清 localStorage 会让路由守卫误判为已登录，形成弹回业务页的循环）
      if (res.code === 2001 || res.code === 2004) {
        kickToLogin(res.message)
        return Promise.reject(res)
      }
      ElMessage.error(res.message || '操作失败')
      return Promise.reject(res)
    }
    return res
  },
  (error) => {
    const status = error.response?.status
    // HTTP 401/403：凭证失效或无权限（未走业务码路径），同样清理登录态跳转
    if (status === 401) {
      kickToLogin('登录已过期，请重新登录')
      return Promise.reject(error)
    }
    if (status === 403) {
      ElMessage.error('没有访问权限，请联系管理员')
      return Promise.reject(error)
    }
    const msg = error.response
      ? '请求失败（HTTP ' + status + '）'
      : '网络异常，请确认后端服务已启动（默认 18080 端口）'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default service
