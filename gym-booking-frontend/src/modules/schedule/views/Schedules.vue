<template>
  <div class="page">
    <div class="page-head">
      <h2>排期管理</h2>
      <div>
        <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" class="mr8"
                        :clearable="false" @change="load" />
        <el-button type="primary" :icon="Plus" @click="openCreate">新增时段</el-button>
      </div>
    </div>

    <div class="card">
      <el-table :data="list" border v-loading="loading">
        <el-table-column label="时段" min-width="200">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
          </template>
        </el-table-column>
        <el-table-column label="课程" prop="courseName" min-width="140" />
        <el-table-column label="场地" prop="venueName" width="130" />
        <el-table-column label="已约/容量" width="120">
          <template #default="{ row }">{{ row.bookedCount }} / {{ row.capacity }}</template>
        </el-table-column>
        <el-table-column label="剩余" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.remaining > 0 ? 'success' : 'danger'">
              {{ row.remaining }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="预约截止" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookingDeadline) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">{{ row.statusLabel || (row.status === 1 ? '开放预约' : '已关闭') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">调整</el-button>
            <el-button link type="danger" :disabled="row.status !== 1" @click="doClose(row)">
              关闭
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !list.length" description="该日期暂无排期" />
    </div>

    <el-dialog v-model="visible" :title="editId ? '调整时段' : '新增时段'" width="600px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="课程" required>
          <el-select v-model="form.courseId" style="width: 100%" @change="onCourseChange">
            <el-option v-for="c in courses" :key="c.courseId" :label="c.courseName" :value="c.courseId" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                          style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                          style="width: 100%" />
        </el-form-item>
        <el-form-item label="场地">
          <el-select v-model="form.venueId" style="width: 100%">
            <el-option v-for="v in venues" :key="v.venueId"
                       :label="v.venueName + '（容量 ' + v.capacity + '）'" :value="v.venueId" />
          </el-select>
        </el-form-item>
        <el-form-item label="开放名额">
          <el-input-number v-model="form.capacity" :min="1" :max="200" />
        </el-form-item>
        <el-form-item label="预约截止时间">
          <el-date-picker v-model="form.bookingDeadline" type="datetime"
                          value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%"
                          placeholder="留空则默认提前 30 分钟截止" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="例如：器械课需自备护具" />
        </el-form-item>
        <el-alert type="info" :closable="false"
                  title="保存时后端会校验场地与教练在该时间窗是否冲突（规则 R1/R2），冲突则拒绝创建" />
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { mySchedules, listCourses, listVenues, createSchedule, updateSchedule, closeSchedule } from '@/api'
import { fetchAllRecords } from '@/shared/utils/paging'
import { fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const courses = ref([])
const venues = ref([])
const date = ref(localToday())

// toISOString() 基于 UTC，东八区 0-8 点会得到"昨天"，改用本地日期
function localToday() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const visible = ref(false)
const editId = ref(null)
const form = reactive({
  courseId: null, startTime: '', endTime: '', capacity: 20,
  bookingDeadline: '', venueId: null, coachId: null, remark: ''
})

async function load() {
  loading.value = true
  try {
    const res = await mySchedules(date.value)
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function loadBase() {
  // 课程下拉需完整列表，分页拉全避免超过首页条数后选项缺失
  const [c, v] = await Promise.all([fetchAllRecords(listCourses), listVenues()])
  courses.value = c
  venues.value = v.data || []
}

function onCourseChange(id) {
  const c = courses.value.find((x) => x.courseId === id)
  if (c) {
    form.venueId = c.venueId
    form.coachId = c.coachId
    form.capacity = c.capacity
  }
}

function reset() {
  form.courseId = null
  form.startTime = ''
  form.endTime = ''
  form.capacity = 20
  form.bookingDeadline = ''
  form.venueId = null
  form.coachId = null
  form.remark = ''
}

function openCreate() {
  editId.value = null
  reset()
  visible.value = true
}

function openEdit(row) {
  editId.value = row.scheduleId
  form.courseId = row.courseId
  form.startTime = row.startTime
  form.endTime = row.endTime
  form.capacity = row.capacity
  form.bookingDeadline = row.bookingDeadline
  form.venueId = row.venueId
  form.coachId = row.coachId
  form.remark = row.remark || ''
  visible.value = true
}

async function save() {
  if (!form.courseId || !form.startTime || !form.endTime) {
    ElMessage.warning('课程与起止时间为必填项')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await updateSchedule(editId.value, { ...form })
      ElMessage.success('时段已更新')
    } else {
      await createSchedule({ ...form })
      ElMessage.success('时段创建成功')
    }
    visible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function doClose(row) {
  let value
  try {
    ;({ value } = await ElMessageBox.prompt('请填写关闭原因', '关闭时段', {
      inputPlaceholder: '例如：场地临时检修',
      confirmButtonText: '确认关闭'
    }))
  } catch {
    return // 用户取消关闭操作
  }
  await closeSchedule(row.scheduleId, value || '教练关闭')
  ElMessage.success('时段已关闭')
  load()
}

onMounted(() => {
  loadBase()
  load()
})

// keep-alive 缓存页重新进入时刷新排期（名额与时段状态可能已被他人变更）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  load()
})
</script>

<style scoped>
.mr8 { margin-right: 8px; }
</style>
