<template>
  <!-- 按需引入后 locale 改由 ConfigProvider 提供（替代原 app.use(ElementPlus, { locale })) -->
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>
