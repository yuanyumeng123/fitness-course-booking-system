/** 时间与字典格式化工具 */

export function fmtTime(v) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 16)
}

export function fmtDate(v) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 10)
}

export function weekdayOf(v) {
  if (!v) return ''
  const d = new Date(String(v).replace('T', ' ').replace(/-/g, '/'))
  if (Number.isNaN(d.getTime())) return ''
  return ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
}

export function hhmm(v) {
  if (!v) return ''
  return String(v).slice(11, 16)
}

export const DIFFICULTY = { 1: '入门', 2: '进阶', 3: '高级' }
export const DIFFICULTY_TAG = { 1: 'success', 2: 'warning', 3: 'danger' }

export const CATEGORIES = ['搏击', '有氧', '瑜伽', '力量', '拉伸']

export const GOALS = ['减脂', '增肌', '塑形', '康复', '减压']

export const TIME_SLOTS = [
  { value: 'MORNING', label: '上午（6:00-12:00）' },
  { value: 'AFTERNOON', label: '下午（12:00-18:00）' },
  { value: 'EVENING', label: '晚间（18:00-22:00）' }
]

export const CALORIE_PREFS = [
  { value: 'LOW', label: '低强度' },
  { value: 'MEDIUM', label: '中等强度' },
  { value: 'HIGH', label: '高强度' }
]

export const BOOKING_STATUS_TAG = {
  PENDING: 'warning',
  CONFIRMED: 'primary',
  FINISHED: 'success',
  NOSHOW: 'danger',
  REJECTED: 'info',
  CANCELLED: 'info'
}

export function percent(v) {
  if (v === null || v === undefined) return '-'
  return (Number(v) * 100).toFixed(1) + '%'
}
