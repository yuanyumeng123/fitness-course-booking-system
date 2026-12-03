<template>
  <div class="page">
    <div class="page-head"><h2>签到核销</h2></div>

    <div class="card mb16">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="待核销预约（已确认）" name="todo">
          <el-table :data="todo" border v-loading="loading">
            <el-table-column label="预约单号" prop="bookingNo" width="200" />
            <el-table-column label="会员" prop="memberName" width="100" />
            <el-table-column label="课程" prop="courseName" min-width="130" />
            <el-table-column label="上课时间" min-width="180">
              <template #default="{ row }">
                {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="240" fixed="right">
              <template #default="{ row }">
                <el-button link type="success" @click="verify(row)">核销签到</el-button>
                <el-button link type="warning" @click="makeup(row)">异常补签</el-button>
                <el-button link type="info" @click="comment(row)">记录备注</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading && !todo.length" description="暂无待核销预约" />
        </el-tab-pane>

        <el-tab-pane label="核销记录" name="records">
          <el-table :data="records" border v-loading="loading">
            <el-table-column label="预约单号" prop="bookingNo" width="200" />
            <el-table-column label="会员" prop="memberName" width="100" />
            <el-table-column label="课程" prop="courseName" min-width="130" />
            <el-table-column label="签到时间" width="160">
              <template #default="{ row }">{{ fmtTime(row.checkinTime) }}</template>
            </el-table-column>
            <el-table-column label="方式" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="row.checkinType === 'MAKEUP' ? 'warning' : 'success'">
                  {{ row.checkinTypeLabel || row.statusLabel }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="说明" prop="remark" min-width="150" />
          </el-table>
          <el-pagination class="mt12" background layout="total, prev, pager, next"
                         :total="recordTotal" v-model:current-page="rq.pageNum"
                         @current-change="loadRecords" />
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { manageBookings, verifyCheckin, makeupCheckin, commentBooking, checkinRecords } from '@/api'
import { fetchAllRecords } from '@/shared/utils/paging'
import { fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const tab = ref('todo')
const todo = ref([])
const records = ref([])
const recordTotal = ref(0)
const rq = reactive({ pageNum: 1, pageSize: 10 })

async function loadTodo() {
  loading.value = true
  try {
    // 待核销列表分页拉全，避免待核销预约超过首页条数后被截断
    todo.value = await fetchAllRecords(manageBookings, { status: 'CONFIRMED' })
  } finally {
    loading.value = false
  }
}

async function loadRecords() {
  loading.value = true
  try {
    const res = await checkinRecords(rq)
    records.value = res.data.records || []
    recordTotal.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function onTab(name) {
  if (name === 'todo') loadTodo()
  else loadRecords()
}

async function verify(row) {
  try {
    await ElMessageBox.confirm('确认对该预约执行核销？核销后将生成学习记录', '核销签到', { type: 'warning' })
  } catch {
    return // 用户取消操作
  }
  try {
    await verifyCheckin({ bookingId: row.bookingId, remark: '教练现场核销' })
    ElMessage.success('核销成功')
    loadTodo()
    loadRecords()
  } catch {
    // 失败提示已由响应拦截器统一弹出，此处不重复弹窗
  }
}

async function makeup(row) {
  let value
  try {
    ;({ value } = await ElMessageBox.prompt('请填写补签说明（如设备故障、签到机异常）', '异常补签', {
      inputPlaceholder: '补签原因',
      confirmButtonText: '确认补签'
    }))
  } catch {
    return // 用户取消操作
  }
  try {
    await makeupCheckin({ bookingId: row.bookingId, remark: value || '人工补签' })
    ElMessage.success('补签完成')
    loadTodo()
    loadRecords()
  } catch {
    // 失败提示已由响应拦截器统一弹出，此处不重复弹窗
  }
}

async function comment(row) {
  let value
  try {
    ;({ value } = await ElMessageBox.prompt('填写该会员本次课程的记录备注', '记录备注', {
      inputPlaceholder: '例如：状态良好，建议提升强度'
    }))
  } catch {
    return // 用户取消操作
  }
  await commentBooking(row.bookingId, value || '')
  ElMessage.success('备注已记录')
}

onMounted(() => {
  loadTodo()
  loadRecords()
})

// keep-alive 缓存页重新进入时刷新（待核销列表实时性要求高）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  loadTodo()
  loadRecords()
})
</script>
