<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-title">
        <h1>会员注册</h1>
        <p class="muted">注册申请提交后，需管理员审核通过方可登录</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" label-position="top"
               @keyup.enter="onSubmit">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" placeholder="4-20 位字母、数字或下划线" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="请输入真实姓名" :prefix-icon="Postcard" clearable />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="选填，用于通知与找回" :prefix-icon="Iphone" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="8-32 位，须包含字母和数字"
                    :prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="请再次输入密码"
                    :prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" style="width: 100%" :loading="loading" @click="onSubmit">
            提交注册申请
          </el-button>
        </el-form-item>
      </el-form>

      <div class="foot">
        已有账号？<el-link type="primary" :underline="false" @click="router.push('/login')">返回登录</el-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Postcard, Iphone } from '@element-plus/icons-vue'
import { register } from '@/modules/auth/api'

const router = useRouter()

const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', realName: '', phone: '', password: '', confirmPassword: '' })

const rules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{4,20}$/, message: '账号须为 4-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/, message: '密码须为 8-32 位且同时包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

async function onSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return // 表单校验未通过（校验提示由表单项展示）
  }
  loading.value = true
  try {
    await register({
      username: form.username,
      password: form.password,
      realName: form.realName,
      phone: form.phone || undefined
    })
    ElMessage.success('注册申请已提交，请等待管理员审核')
    router.push('/login')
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
.login-title { text-align: center; margin-bottom: 18px; }
.login-title h1 { font-size: 21px; margin: 0 0 8px; }
.foot { text-align: center; font-size: 13px; }
</style>
