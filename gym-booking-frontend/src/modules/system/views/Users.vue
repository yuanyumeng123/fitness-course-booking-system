<template>
  <div class="page">
    <div class="page-head">
      <h2>用户与权限</h2>
      <span class="muted">RBAC：用户 → 角色 → 权限；此处展示的数据与实际鉴权同源</span>
    </div>

    <el-tabs v-model="tab">
      <el-tab-pane label="用户列表" name="users">
        <div class="card mb16">
          <el-form :inline="true" :model="query">
            <el-form-item label="关键词">
              <el-input v-model="query.keyword" placeholder="账号/姓名" clearable style="width: 170px"
                        @keyup.enter="search" />
            </el-form-item>
            <el-form-item label="角色类型">
              <el-select v-model="query.userType" placeholder="全部" clearable style="width: 160px">
                <el-option v-for="t in userTypes" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
                <el-option label="启用" :value="1" />
                <el-option label="禁用" :value="0" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="search">查询</el-button>
              <el-button @click="reset">重置</el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="card">
          <el-table :data="list" border v-loading="loading">
            <el-table-column label="ID" prop="userId" width="70" />
            <el-table-column label="账号" prop="username" width="120" />
            <el-table-column label="姓名" prop="realName" width="100" />
            <el-table-column label="手机号（脱敏）" prop="maskedPhone" width="130" />
            <el-table-column label="用户类型" prop="userTypeLabel" width="120" />
            <el-table-column label="角色" min-width="140">
              <template #default="{ row }">
                <el-tag v-for="r in row.roleNames" :key="r" size="small" class="mr4">{{ r }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="权限数" width="90">
              <template #default="{ row }">{{ (row.permissions || []).length }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
                  {{ row.statusLabel }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最近登录" width="160">
              <template #default="{ row }">{{ fmtTime(row.lastLogin) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="300" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPerm(row)">权限明细</el-button>
                <el-button link type="primary" @click="openRoles(row)">分配角色</el-button>
                <el-button link type="warning" @click="openReset(row)">重置口令</el-button>
                <el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="toggle(row)">
                  {{ row.status === 1 ? '禁用' : '启用' }}
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                         :total="total" v-model:current-page="query.pageNum"
                         v-model:page-size="query.pageSize" :page-sizes="[10, 20, 50]"
                         @current-change="loadUsers" @size-change="search" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="注册审核" name="registrations">
        <div class="card">
          <el-alert class="mb16" type="info" :closable="false"
                    title="会员自助注册的账号需审核：通过后启用账号；拒绝则记录原因并保留 2 天供申诉，到期自动物理删除" />
          <el-table :data="regList" border v-loading="regLoading">
            <el-table-column label="ID" prop="userId" width="70" />
            <el-table-column label="账号" prop="username" width="140" />
            <el-table-column label="姓名" prop="realName" width="120" />
            <el-table-column label="手机号（脱敏）" prop="maskedPhone" width="140" />
            <el-table-column label="申请时间" width="180">
              <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button link type="success" @click="approveReg(row)">通过</el-button>
                <el-button link type="danger" @click="rejectReg(row)">拒绝</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination class="mt12" background layout="total, prev, pager, next"
                         :total="regTotal" v-model:current-page="regQuery.pageNum"
                         v-model:page-size="regQuery.pageSize"
                         @current-change="loadRegistrations" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="角色权限矩阵" name="roles">
        <div class="card">
          <el-table :data="roles" border v-loading="roleLoading">
            <el-table-column label="角色编码" prop="roleCode" width="130" />
            <el-table-column label="角色名称" prop="roleName" width="140" />
            <el-table-column label="说明" prop="description" min-width="200" show-overflow-tooltip />
            <el-table-column label="用户数" prop="userCount" width="90" />
            <el-table-column label="权限清单" min-width="360">
              <template #default="{ row }">
                <el-tag v-for="p in row.permissions" :key="p" size="small" class="mr4 mb4">
                  {{ p }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 权限明细 -->
    <el-dialog v-model="permVisible" title="用户权限明细" width="560px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="账号">{{ current?.username }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ (current?.roleNames || []).join('、') }}</el-descriptions-item>
        <el-descriptions-item label="权限编码">
          <el-tag v-for="p in current?.permissions || []" :key="p" size="small" class="mr4 mb4">
            {{ p }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>
      <el-alert class="mt12" type="info" :closable="false"
                title="手机号等个人信息以脱敏形式展示，符合最小必要原则" />
    </el-dialog>

    <!-- 分配角色 -->
    <el-dialog v-model="roleVisible" title="分配角色" width="460px">
      <el-form label-width="80px">
        <el-form-item label="账号">{{ current?.username }}</el-form-item>
        <el-form-item label="角色">
          <el-checkbox-group v-model="selectedRoles">
            <el-checkbox v-for="r in roles" :key="r.roleId" :value="r.roleId">
              {{ r.roleName }}（{{ r.roleCode }}）
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置口令 -->
    <el-dialog v-model="resetVisible" title="重置口令" width="420px">
      <el-form label-width="80px">
        <el-form-item label="账号">{{ resetTarget?.username }}</el-form-item>
        <el-form-item label="新口令">
          <el-input v-model="resetForm.newPassword" type="password" show-password autocomplete="off"
                    placeholder="8-32 位，须包含字母和数字" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetSubmitting" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import {
  listUserTypes, listRoles, listUsers, listRegistrations, reviewRegistration,
  resetUserPassword, toggleUserStatus, updateUserRoles
} from '@/api'
import { fmtTime } from '@/shared/utils/format'

const loading = ref(false)
const roleLoading = ref(false)
const saving = ref(false)
const tab = ref('users')

const list = ref([])
const total = ref(0)
const roles = ref([])
const userTypes = ref([])

const query = reactive({ keyword: '', userType: '', status: null, pageNum: 1, pageSize: 10 })

async function loadUsers() {
  loading.value = true
  try {
    const res = await listUsers(query)
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

async function loadRoles() {
  roleLoading.value = true
  try {
    const res = await listRoles()
    roles.value = res.data || []
  } finally {
    roleLoading.value = false
  }
}

async function loadUserTypes() {
  const res = await listUserTypes()
  userTypes.value = res.data || []
}

function search() {
  query.pageNum = 1
  loadUsers()
}

function reset() {
  query.keyword = ''
  query.userType = ''
  query.status = null
  search()
}

const permVisible = ref(false)
const roleVisible = ref(false)
const current = ref(null)
const selectedRoles = ref([])

function openPerm(row) {
  current.value = row
  permVisible.value = true
}

function openRoles(row) {
  current.value = row
  selectedRoles.value = (roles.value.filter((r) => (row.roles || []).includes(r.roleCode)))
    .map((r) => r.roleId)
  roleVisible.value = true
}

async function saveRoles() {
  if (!selectedRoles.value.length) {
    ElMessage.warning('请至少选择一个角色')
    return
  }
  saving.value = true
  try {
    await updateUserRoles(current.value.userId, selectedRoles.value)
    ElMessage.success('角色已更新，该用户权限同步生效')
    roleVisible.value = false
    loadUsers()
  } finally {
    saving.value = false
  }
}

/* ---------------- 注册审核 ---------------- */
const regLoading = ref(false)
const regList = ref([])
const regTotal = ref(0)
const regQuery = reactive({ pageNum: 1, pageSize: 10 })

async function loadRegistrations() {
  regLoading.value = true
  try {
    const res = await listRegistrations(regQuery)
    regList.value = res.data.records || []
    regTotal.value = res.data.total || 0
  } finally {
    regLoading.value = false
  }
}

async function approveReg(row) {
  try {
    await ElMessageBox.confirm(
      '确认通过 ' + row.username + ' 的注册申请？通过后该账号即可登录', '提示', { type: 'warning' })
  } catch {
    return // 用户取消操作
  }
  await reviewRegistration(row.userId, true, '')
  ElMessage.success('注册申请已通过，账号已启用')
  loadRegistrations()
}

async function rejectReg(row) {
  let reason
  try {
    const res = await ElMessageBox.prompt(
      '请输入拒绝 ' + row.username + ' 注册申请的原因（将保留 2 天供申请人查询与申诉）',
      '拒绝注册', {
        type: 'warning',
        inputPlaceholder: '例如：账号信息不符合要求',
        inputValidator: (v) => (v && v.trim() ? true : '拒绝原因不能为空')
      })
    reason = res.value.trim()
  } catch {
    return // 用户取消操作
  }
  await reviewRegistration(row.userId, false, reason)
  ElMessage.success('注册申请已拒绝')
  loadRegistrations()
}

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? '确认启用该账号？' : '确认禁用该账号？禁用后该账号将无法登录', '提示', { type: 'warning' })
  } catch {
    return // 用户取消操作
  }
  await toggleUserStatus(row.userId, next)
  ElMessage.success(next === 1 ? '账号已启用' : '账号已禁用')
  loadUsers()
}

/* ---------------- 重置口令 ---------------- */
const resetVisible = ref(false)
const resetSubmitting = ref(false)
const resetTarget = ref(null)
const resetForm = reactive({ newPassword: '' })

function openReset(row) {
  resetTarget.value = row
  resetForm.newPassword = ''
  resetVisible.value = true
}

async function submitReset() {
  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(resetForm.newPassword)) {
    ElMessage.warning('新口令须为 8-32 位且同时包含字母和数字')
    return
  }
  resetSubmitting.value = true
  try {
    await resetUserPassword(resetTarget.value.userId, resetForm.newPassword)
    ElMessage.success('口令已重置，该用户下次登录请使用新口令')
    resetVisible.value = false
  } finally {
    resetSubmitting.value = false
  }
}

onMounted(() => {
  loadUserTypes()
  loadRoles()
  loadUsers()
  loadRegistrations()
})
</script>

<style scoped>
.mr4 { margin-right: 4px; }
.mb4 { margin-bottom: 4px; }
</style>
