import request from '@/shared/request'

/**
 * 评价与互动模块接口 —— 课后评价、评价列表、教练回复
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 评价与互动 ---------------- */
export const submitEvaluation = (data) => request.post('/evaluations', data)
export const listEvaluations = (params) => request.get('/evaluations', { params })
export const replyEvaluation = (data) => request.post('/evaluations/reply', data)
export const pendingEvaluations = () => request.get('/evaluations/pending')
export const myEvaluations = (params) => request.get('/evaluations/mine', { params })
