import request from '@/shared/request'

/**
 * 统计分析模块接口 —— 运营看板、利用率与趋势、教练工作台
 * 所有请求经 @/shared/request 统一注入 token 并解包 Result<T>
 */

/* ---------------- 统计与可视化 ---------------- */
export const statsOverview = () => request.get('/admin/stats/overview')
export const statsUtilization = (params) => request.get('/admin/stats/utilization', { params })
export const statsTrend = (days) => request.get('/admin/stats/trend', { params: { days } })
export const statsCategory = () => request.get('/admin/stats/category')
export const statsScore = () => request.get('/admin/stats/score')
export const coachWorkbench = () => request.get('/coach/workbench')
