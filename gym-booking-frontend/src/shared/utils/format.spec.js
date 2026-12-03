import { describe, expect, it } from 'vitest'
import {
  BOOKING_STATUS_TAG,
  CALORIE_PREFS,
  CATEGORIES,
  DIFFICULTY,
  DIFFICULTY_TAG,
  GOALS,
  TIME_SLOTS,
  fmtDate,
  fmtTime,
  hhmm,
  percent,
  weekdayOf
} from './format'

describe('format 工具（时间与字典格式化）', () => {
  it('fmtTime：去掉 T 并截断到分钟', () => {
    expect(fmtTime('2026-10-13T19:30:00')).toBe('2026-10-13 19:30')
    expect(fmtTime('')).toBe('-')
    expect(fmtTime(null)).toBe('-')
    expect(fmtTime(undefined)).toBe('-')
  })

  it('fmtDate：仅保留日期部分', () => {
    expect(fmtDate('2026-10-13T19:30:00')).toBe('2026-10-13')
    expect(fmtDate(null)).toBe('-')
  })

  it('hhmm：取时分', () => {
    expect(hhmm('2026-10-13T19:30:00')).toBe('19:30')
    expect(hhmm(null)).toBe('')
  })

  it('weekdayOf：按本地时间计算星期', () => {
    // 2026-10-13 为周二
    expect(weekdayOf('2026-10-13T19:30:00')).toBe('周二')
    expect(weekdayOf('2026-10-18T08:00:00')).toBe('周日')
    expect(weekdayOf('')).toBe('')
    expect(weekdayOf('not-a-date')).toBe('')
  })

  it('percent：数值转百分比，空值给占位符', () => {
    expect(percent(0.853)).toBe('85.3%')
    expect(percent(0)).toBe('0.0%')
    expect(percent(null)).toBe('-')
    expect(percent(undefined)).toBe('-')
  })

  it('业务字典完备（难度 / 分类 / 目标 / 时段 / 状态色）', () => {
    expect(DIFFICULTY[1]).toBe('入门')
    expect(DIFFICULTY_TAG[3]).toBe('danger')
    expect(CATEGORIES).toContain('瑜伽')
    expect(GOALS).toContain('减脂')
    expect(TIME_SLOTS.map((t) => t.value)).toContain('MORNING')
    expect(CALORIE_PREFS.map((c) => c.value)).toEqual(['LOW', 'MEDIUM', 'HIGH'])
    expect(BOOKING_STATUS_TAG.PENDING).toBe('warning')
    expect(BOOKING_STATUS_TAG.FINISHED).toBe('success')
  })
})
