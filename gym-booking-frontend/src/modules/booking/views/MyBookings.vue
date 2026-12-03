<template>
  <div class="page">
    <div class="page-head"><h2>我的预约</h2></div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始" end-placeholder="结束" style="width: 240px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="list" border v-loading="loading">
        <el-table-column label="预约单号" prop="bookingNo" width="200" />
        <el-table-column label="课程" min-width="150">
          <template #default="{ row }">
            <el-link type="primary" @click="$router.push('/courses/' + row.courseId)">
              {{ row.courseName }}
            </el-link>
            <div class="muted">{{ row.category }}</div>
          </template>
        </el-table-column>
        <el-table-column label="上课时间" min-width="190">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
            <div class="muted">{{ weekdayOf(row.startTime) }} · {{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="BOOKING_STATUS_TAG[row.status]" size="small">{{ row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="detail(row)">详情</el-button>
            <el-button v-if="row.checkinable" link type="success" @click="doCheckin(row)">
              自助签到
            </el-button>
            <el-button v-if="row.evaluable" link type="warning" @click="openEval(row)">
              去评价
            </el-button>
            <el-button v-if="row.cancellable" link type="danger" @click="doCancel(row)">
              取消预约
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无预约记录，去课程中心挑一门课吧" />

      <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum"
                     v-model:page-size="query.pageSize" :page-sizes="[5, 10, 20]"
                     @current-change="load" @size-change="search" />
    </div>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="预约详情" width="560px">
      <el-descriptions :column="1" border v-if="current">
        <el-descriptions-item label="预约单号">{{ current.bookingNo }}</el-descriptions-item>
        <el-descriptions-item label="课程">{{ current.courseName }}</el-descriptions-item>
        <el-descriptions-item label="时段">
          {{ fmtTime(current.startTime) }} ~ {{ hhmm(current.endTime) }}（{{ weekdayOf(current.startTime) }}）
        </el-descriptions-item>
        <el-descriptions-item label="场地">{{ current.venueName }}</el-descriptions-item>
        <el-descriptions-item label="教练">{{ current.coachName }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="BOOKING_STATUS_TAG[current.status]" size="small">{{ current.statusLabel }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="备注">{{ current.remark || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核意见">{{ current.auditRemark || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <!-- 评价 -->
    <el-dialog v-model="evalVisible" title="课程评价" width="520px">
      <el-form label-width="90px">
        <el-form-item label="课程">{{ current?.courseName }}</el-form-item>
        <el-form-item label="课程评分">
          <el-rate v-model="evalForm.score" />
        </el-form-item>
        <el-form-item label="教练评分">
          <el-rate v-model="evalForm.coachScore" />
        </el-form-item>
        <el-form-item label="评价内容">
          <el-input v-model="evalForm.content" type="textarea" :rows="4" maxlength="500"
                    show-word-limit placeholder="说说本次课程的感受，帮助他人选择" />
        </el-form-item>
        <el-form-item label="匿名评价">
          <el-switch v-model="evalForm.anonymous" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="evalVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitEval">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { myBookings, cancelBooking, selfCheckin, submitEvaluation } from '@/api'
import { BOOKING_STATUS_TAG, fmtTime, hhmm, weekdayOf } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const range = ref([])

const query = reactive({ status: '', from: '', to: '', pageNum: 1, pageSize: 10 })

const statusOptions = [
  { value: 'PENDING', label: '待审核' },
  { value: 'CONFIRMED', label: '已确认' },
  { value: 'FINISHED', label: '已完成' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'NOSHOW', label: '爽约' }
]

watch(range, (v) => {
  query.from = v && v[0] ? v[0] : ''
  query.to = v && v[1] ? v[1] : ''
})

async function load() {
  loading.value = true
  try {
    const res = await myBookings(query)
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  query.status = ''
  range.value = []
  query.from = ''
  query.to = ''
  search()
}

const detailVisible = ref(false)
const current = ref(null)

function detail(row) {
  current.value = row
  detailVisible.value = true
}

async function doCancel(row) {
  let value
  try {
    ;({ value } = await ElMessageBox.prompt('请填写取消原因', '取消预约', {
      inputPlaceholder: '例如：时间冲突',
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想'
    }))
  } catch {
    return // 用户取消操作
  }
  await cancelBooking(row.bookingId, value || '会员主动取消')
  ElMessage.success('已取消预约，名额已释放')
  load()
}

async function doCheckin(row) {
  try {
    await selfCheckin(row.bookingId)
    ElMessage.success('签到成功')
    load()
  } catch {
    // 失败提示已由响应拦截器统一弹出（如"不在签到时间窗口内"），此处不重复弹窗
  }
}

const evalVisible = ref(false)
const submitting = ref(false)
const evalForm = reactive({ bookingId: null, score: 5, coachScore: 5, content: '', anonymous: false })

function openEval(row) {
  current.value = row
  evalForm.bookingId = row.bookingId
  evalForm.score = 5
  evalForm.coachScore = 5
  evalForm.content = ''
  evalForm.anonymous = false
  evalVisible.value = true
}

async function submitEval() {
  submitting.value = true
  try {
    await submitEvaluation({ ...evalForm })
    ElMessage.success('评价提交成功，课程评分已更新')
    evalVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(load)

// keep-alive 缓存页重新进入时刷新列表（预约状态可能在其他页面变化）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  load()
})

</script>
