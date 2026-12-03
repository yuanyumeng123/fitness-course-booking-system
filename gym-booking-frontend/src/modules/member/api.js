import request from '@/shared/request'

/**
 * 会员服务模块接口 —— 训练偏好维护、会员运动统计
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 会员偏好与个人数据 ---------------- */
export const getPreference = () => request.get('/member/preference')
export const savePreference = (data) => request.put('/member/preference', data)
export const memberStats = () => request.get('/member/stats')
