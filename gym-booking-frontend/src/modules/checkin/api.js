import request from '@/shared/request'

/**
 * 签到核销模块接口 —— 自助签到、教练核销、补签、签到与学习记录
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 签到核销与学习记录 ---------------- */
export const selfCheckin = (bookingId) => request.post('/checkin/' + bookingId)
export const verifyCheckin = (data) => request.post('/checkin/verify', data)
export const makeupCheckin = (data) => request.post('/checkin/makeup', data)
export const checkinRecords = (params) => request.get('/checkin/records', { params })
export const learningRecords = (params) => request.get('/checkin/learning-records', { params })
export const commentBooking = (bookingId, comment) =>
  request.post('/checkin/comment/' + bookingId, null, { params: { comment } })
