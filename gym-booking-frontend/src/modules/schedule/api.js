import request from '@/shared/request'

/**
 * 排课与时段管理模块接口 —— 教练开放时段增删改、我的排期
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 教练排课与时段 ---------------- */
export const mySchedules = (date) => request.get('/coach/schedules/mine', { params: { date } })
export const createSchedule = (data) => request.post('/coach/schedules', data)
export const updateSchedule = (id, data) => request.put('/coach/schedules/' + id, data)
export const closeSchedule = (id, reason) =>
  request.delete('/coach/schedules/' + id, { params: { reason } })
