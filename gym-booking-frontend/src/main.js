import { createApp } from 'vue'
import { createPinia } from 'pinia'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
// Element Plus 已按需引入（unplugin-vue-components）：模板组件自动注入，
// 此处仅需手动补充以 JS 方式调用的 ElMessage / ElMessageBox 样式
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'

import App from './App.vue'
import router from './router'
import './shared/styles/index.css'

const app = createApp(App)

// 图标仍全局注册：菜单等处通过 <component :is="iconName"/> 动态使用
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia())
app.use(router)
app.mount('#app')
