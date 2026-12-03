import { vi } from 'vitest'

/**
 * jsdom 缺失的浏览器 API 兜底：
 * Element Plus 的容器 / 表格类组件会用到 ResizeObserver、matchMedia，
 * 在 jsdom 下补上桩实现，避免组件挂载阶段报错。
 */
class ResizeObserverStub {
  observe() {}
  unobserve() {}
  disconnect() {}
}

globalThis.ResizeObserver = globalThis.ResizeObserver || ResizeObserverStub

if (!window.matchMedia) {
  window.matchMedia = vi.fn().mockImplementation((query) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn()
  }))
}
