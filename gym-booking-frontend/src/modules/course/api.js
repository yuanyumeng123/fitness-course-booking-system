import request from '@/shared/request'

/**
 * 课程与时段模块接口 —— 课程检索与详情、开放时段、场馆
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 课程与时段 ---------------- */
export const listCourses = (params) => request.get('/courses', { params })
export const getCourse = (id) => request.get('/courses/' + id)
export const getCourseSchedules = (id) => request.get('/courses/' + id + '/schedules')
export const listVenues = () => request.get('/venues')
export const listCoaches = () => request.get('/coaches')
