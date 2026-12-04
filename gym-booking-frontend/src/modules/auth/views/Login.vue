<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-title">
        <h1>健身课程预订系统</h1>
        <p class="muted">基于推荐算法的课程预订 / 时段冲突校验 / 签到核销 / 评价统计</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="onSubmit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码"
                    :prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" style="width: 100%" :loading="loading" @click="onSubmit">
            登 录
          </el-button>
        </el-form-item>
      </el-form>

      <el-divider><span class="muted">演示账号（密码均为 123456）</span></el-divider>
      <div class="quick">
        <el-tag v-for="a in accounts" :key="a.username" class="quick-tag"
                :type="a.type" effect="plain" @click="fill(a.username)">
          {{ a.label }}
        </el-tag>
      </div>

      <div class="foot">
        还没有账号？<el-link type="primary" :underline="false" @click="router.push('/register')">会员注册</el-link>
      </div>

      <el-alert class="mt12" type="info" :closable="false"
                title="演示数据为模拟/脱敏数据，按最小必要原则授权，不收集与业务无关的个人信息" />
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/shared/store/user'
import { firstAllowedPath } from '@/router'

const router = useRouter()
const store = useUserStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({ username: 'member01', password: '123456' })

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const accounts = [
  { username: 'member01', label: '会员 member01', type: 'primary' },
  { username: 'coach01', label: '教练 coach01', type: 'success' },
  { username: 'teach01', label: '教学管理 teach01', type: 'warning' },
  { username: 'admin', label: '系统管理员 admin', type: 'danger' }
]

function fill(u) {
  form.username = u
  form.password = '123456'
}

async function onSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return // 表单校验未通过（校验提示由表单项展示）
  }
  loading.value = true
  try {
    const user = await store.login(form)
    ElMessage.success('欢迎回来，' + (user.realName || user.username))
    router.push(firstAllowedPath(store))
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  height: 100%; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f2d3d 0%, #2b5876 55%, #4e8cff 100%);
}
.login-card {
  width: 420px; background: #fff; border-radius: 12px; padding: 34px 34px 26px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.25);
}
.login-title { text-align: center; margin-bottom: 22px; }
.login-title h1 { font-size: 21px; margin: 0 0 8px; }
.quick { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; }
.quick-tag { cursor: pointer; }
.foot { text-align: center; margin-top: 12px; font-size: 13px; }
</style>
