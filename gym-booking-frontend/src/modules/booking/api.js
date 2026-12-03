import request from '@/shared/request'

/**
 * 预约与审核模块接口 —— 预约提交/取消/查询、冲突预检、教练审核、管理端预约
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 预约与审核 ---------------- */
export const createBooking = (data) => request.post('/bookings', data)
export const myBookings = (params) => request.get('/bookings/my', { params })
export const cancelBooking = (id, reason) =>
  request.post('/bookings/' + id + '/cancel', null, { params: { reason } })
export const manageBookings = (params) => request.get('/bookings/manage', { params })
export const auditBooking = (data) => request.post('/bookings/audit', data)
export const precheck = (scheduleId) => request.get('/bookings/precheck/' + scheduleId)
