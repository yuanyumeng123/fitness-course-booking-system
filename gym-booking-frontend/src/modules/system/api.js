import request from '@/shared/request'

/**
 * 系统管理模块接口 —— 课程管理、操作日志、用户与权限
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 系统管理与课程维护 ---------------- */
export const createCourse = (data) => request.post('/admin/courses', data)
export const updateCourse = (id, data) => request.put('/admin/courses/' + id, data)
export const changeCourseStatus = (id, status) =>
  request.put('/admin/courses/' + id + '/status', null, { params: { status } })

export const listLogs = (params) => request.get('/admin/logs', { params })

/* 用户与权限（RBAC） */
export const listUsers = (params) => request.get('/admin/users', { params })
export const listRegistrations = (params) => request.get('/admin/registrations', { params })
export const reviewRegistration = (userId, approved, reason) =>
  request.put('/admin/users/' + userId + '/review', { approved, reason })
export const listRoles = () => request.get('/admin/roles')
export const listUserTypes = () => request.get('/admin/user-types')
export const updateUserRoles = (userId, roleIds) =>
  request.put('/admin/users/' + userId + '/roles', { roleIds })
export const toggleUserStatus = (userId, status) =>
  request.put('/admin/users/' + userId + '/status', null, { params: { status } })
export const resetUserPassword = (userId, newPassword) =>
  request.put('/admin/users/' + userId + '/password', { newPassword })
