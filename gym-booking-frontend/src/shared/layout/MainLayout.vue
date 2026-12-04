<template>
  <el-container style="height: 100%">
    <el-aside width="224px" class="aside">
      <div class="brand">
        <el-icon><Basketball /></el-icon>
        <span>健身课程预订系统</span>
      </div>
      <el-menu :default-active="route.path" router class="menu" background-color="#1f2d3d"
               text-color="#c0c8d4" active-text-color="#ffffff">
        <el-menu-item-group v-for="g in menuGroups" :key="g.key" :title="g.title">
          <el-menu-item v-for="m in g.items" :key="m.path" :index="m.path">
            <el-icon><component :is="m.icon" /></el-icon>
            <span>{{ m.title }}</span>
          </el-menu-item>
        </el-menu-item-group>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-tag type="info" effect="plain">{{ userTypeLabel }}</el-tag>
          <span class="muted" style="margin-left: 10px">{{ route.meta.title || '' }}</span>
        </div>
        <div class="header-right">
          <el-icon class="mr6"><User /></el-icon>
          <span class="bold">{{ user?.realName || user?.username }}</span>
          <span class="muted" style="margin: 0 12px">{{ user?.maskedPhone || '' }}</span>
          <el-button link type="primary" @click="goProfile">个人资料</el-button>
          <el-button link type="warning" @click="goPassword">修改口令</el-button>
          <el-button link type="danger" @click="onLogout">退出登录</el-button>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <keep-alive :max="6">
            <component :is="Component" />
          </keep-alive>
        </router-view>
      </el-main>
    </el-container>

    <el-dialog v-model="profileVisible" title="个人资料" width="420px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="账号">{{ user?.username }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ user?.realName }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ user?.maskedPhone || '未登记' }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ userTypeLabel }}</el-descriptions-item>
        <el-descriptions-item label="权限">
          <el-tag v-for="p in permissions" :key="p" size="small" class="mr6">{{ p }}</el-tag>
        </el-descriptions-item>
      </el-descriptions>
      <el-alert class="mt12" type="info" :closable="false"
                title="演示环境仅展示脱敏后的必要信息，不收集与业务无关的个人数据" />
    </el-dialog>

    <!-- 修改口令 -->
    <el-dialog v-model="pwdVisible" title="修改口令" width="420px" @closed="resetPwdForm">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="原口令" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="off" />
        </el-form-item>
        <el-form-item label="新口令" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="off"
                    placeholder="8-32 位，须包含字母和数字" />
        </el-form-item>
        <el-form-item label="确认口令" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password autocomplete="off" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSubmitting" @click="submitPassword">保存</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changePassword } from '@/api'
import { useUserStore } from '@/shared/store/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const user = computed(() => store.user)
const permissions = computed(() => store.permissions)
const profileVisible = ref(false)

const USER_TYPE_LABEL = {
  MEMBER: '会员',
  COACH: '教练',
  TEACH_ADMIN: '教学管理人员',
  SYS_ADMIN: '系统管理员'
}
const userTypeLabel = computed(() => USER_TYPE_LABEL[store.userType] || '-')

// 菜单按后端下发的 permissions 动态过滤，并按业务域分组
const GROUP_DEFS = [
  { key: 'member', title: '会员服务', prefix: '' },
  { key: 'coach', title: '教练工作台', prefix: 'coach/' },
  { key: 'admin', title: '管理后台', prefix: 'admin/' }
]

const menuGroups = computed(() => {
  // 按路径定位主布局路由，不依赖数组下标（新增公开页路由会改变索引）
  const children = router.options.routes.find((r) => r.path === '/')?.children || []
  const visible = children.filter((r) => !r.meta.hidden && (!r.meta.perm || store.hasPerm(r.meta.perm)))

  const groups = GROUP_DEFS.map((g) => ({
    key: g.key,
    title: g.title,
    items: visible
      .filter((r) => (g.key === 'member' ? !r.path.includes('/') : r.path.startsWith(g.prefix)))
      .map((r) => ({ path: '/' + r.path, title: r.meta.title, icon: r.meta.icon }))
  }))

  // 只保留有可见项的分组，避免空标题
  return groups.filter((g) => g.items.length > 0)
})


function goProfile() {
  profileVisible.value = true
}

/* ---------------- 修改口令 ---------------- */
const pwdVisible = ref(false)
const pwdSubmitting = ref(false)
const pwdFormRef = ref(null)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原口令', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新口令', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(value)) {
          callback(new Error('8-32 位，须同时包含字母和数字'))
        } else if (value === pwdForm.oldPassword) {
          callback(new Error('新口令不能与原口令相同'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新口令', trigger: 'blur' },
    {
      validator: (rule, value, callback) =>
        value === pwdForm.newPassword ? callback() : callback(new Error('两次输入的口令不一致')),
      trigger: 'blur'
    }
  ]
}

function goPassword() {
  pwdVisible.value = true
}

function resetPwdForm() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  pwdFormRef.value?.clearValidate()
}

async function submitPassword() {
  try {
    await pwdFormRef.value.validate()
  } catch {
    return // 表单校验未通过（校验提示由表单项展示）
  }
  pwdSubmitting.value = true
  try {
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('口令修改成功，请使用新口令重新登录')
    pwdVisible.value = false
    await store.logout()
    router.push('/login')
  } finally {
    pwdSubmitting.value = false
  }
}

async function onLogout() {
  try {
    await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
  } catch {
    return // 用户取消退出
  }
  await store.logout()
  router.push('/login')
}
</script>

<style scoped>
.aside { background: #1f2d3d; overflow-x: hidden; }
.brand {
  height: 56px; display: flex; align-items: center; gap: 8px;
  padding: 0 16px; color: #fff; font-weight: 700; font-size: 15px;
  background: #18232f;
}
.menu { border-right: none; }
/* 分组的标题在深色底上需要单独调色（组件内部节点，需穿透） */
.menu :deep(.el-menu-item-group__title) {
  padding: 14px 0 6px 18px;
  font-size: 12px;
  letter-spacing: 1px;
  color: #78879b;
}
.menu :deep(.el-menu-item) { height: 44px; line-height: 44px; }
.header {
  background: #fff; display: flex; align-items: center; justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06); height: 56px;
}
.header-right { display: flex; align-items: center; }
.main { padding: 0; overflow-y: auto; }
.mr6 { margin-right: 6px; }
</style>
