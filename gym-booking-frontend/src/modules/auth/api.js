import request from '@/shared/request'

/**
 * 身份认证模块接口 —— 登录登出、当前用户信息、修改口令
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 认证 ---------------- */
export const login = (data) => request.post('/auth/login', data)
export const register = (data) => request.post('/auth/register', data)
export const logout = () => request.post('/auth/logout')
export const changePassword = (data) => request.put('/auth/password', data)
