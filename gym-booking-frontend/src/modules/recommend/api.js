import request from '@/shared/request'

/**
 * 智能推荐模块接口 —— 推荐列表与依据解释、反馈采集、权重版本调优
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 智能推荐 ---------------- */
export const recommend = (topN) => request.get('/recommend/courses', { params: { topN } })
export const recommendFeedback = (data) => request.post('/recommend/feedback', data)

/* 权重版本调优 */
export const listWeights = () => request.get('/admin/recommend/weights')
export const listMemberWeights = () => request.get('/admin/recommend/weights/members')
export const saveWeights = (data) => request.post('/admin/recommend/weights', data)
export const activateWeights = (id) => request.post('/admin/recommend/weights/' + id + '/activate')
