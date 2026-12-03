/**
 * 接口统一出口：按功能模块聚合各模块 api.js
 *
 * 页面统一 `import { xxx } from '@/api'`，避免页面直接依赖具体模块路径；
 * 具体实现分散在 src/modules/<功能>/api.js。
 */
export * from '@/modules/auth/api'
export * from '@/modules/course/api'
export * from '@/modules/schedule/api'
export * from '@/modules/booking/api'
export * from '@/modules/checkin/api'
export * from '@/modules/evaluation/api'
export * from '@/modules/recommend/api'
export * from '@/modules/member/api'
export * from '@/modules/stats/api'
export * from '@/modules/system/api'