<template>
  <div class="page">
    <div class="page-head"><h2>签到与学习</h2></div>

    <div class="card mb16">
      <div class="page-head" style="margin-bottom: 8px">
        <span class="bold">待签到课程</span>
        <span class="muted">签到窗口：课程开始前 30 分钟 ~ 结束后（超时可由教练补签）</span>
      </div>
      <el-table :data="checkinable" border size="small">
        <el-table-column label="课程" prop="courseName" min-width="140" />
        <el-table-column label="时段" min-width="190">
          <template #default="{ row }">{{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="场地" prop="venueName" width="130" />
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button type="success" link @click="doCheckin(row)">自助签到</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!checkinable.length" description="暂无可签到的课程" :image-size="70" />
    </div>

    <div class="card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="签到记录" name="checkin">
          <el-table :data="checkinList" border v-loading="loading">
            <el-table-column label="预约单号" prop="bookingNo" width="200" />
            <el-table-column label="课程" prop="courseName" min-width="140" />
            <el-table-column label="会员" prop="memberName" width="100" />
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
            <el-table-column label="备注" prop="remark" min-width="140" />
          </el-table>
          <el-pagination class="mt12" background layout="total, prev, pager, next"
                         :total="checkinTotal" v-model:current-page="cq.pageNum"
                         v-model:page-size="cq.pageSize" @current-change="loadCheckin" />
        </el-tab-pane>

        <el-tab-pane label="学习记录" name="learning">
          <el-table :data="learningList" border v-loading="loading">
            <el-table-column label="课程" prop="courseName" min-width="140" />
            <el-table-column label="实际时长" width="120">
              <template #default="{ row }">{{ row.actualDuration }} 分钟</template>
            </el-table-column>
            <el-table-column label="强度" width="120">
              <template #default="{ row }">
                <el-tag size="small">{{ ['', '低', '中', '高'][row.intensity] || row.intensity }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="完成时间" width="170">
              <template #default="{ row }">{{ fmtTime(row.completeTime) }}</template>
            </el-table-column>
            <el-table-column label="关联预约" prop="bookingId" width="110" />
          </el-table>
          <el-pagination class="mt12" background layout="total, prev, pager, next"
                         :total="learningTotal" v-model:current-page="lq.pageNum"
                         v-model:page-size="lq.pageSize" @current-change="loadLearning" />
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { checkinRecords, learningRecords, myBookings, selfCheckin } from '@/api'
import { fetchAllRecords } from '@/shared/utils/paging'
import { fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const tab = ref('checkin')

const checkinable = ref([])
const checkinList = ref([])
const checkinTotal = ref(0)
const cq = reactive({ pageNum: 1, pageSize: 10 })

const learningList = ref([])
const learningTotal = ref(0)
const lq = reactive({ pageNum: 1, pageSize: 10 })

async function loadCheckinable() {
  // 可签到必然是"已确认"状态：按状态过滤并分页拉全，避免预约多时首页截断漏掉可签到课程
  const all = await fetchAllRecords(myBookings, { status: 'CONFIRMED' })
  checkinable.value = all.filter((b) => b.checkinable)
}

async function loadCheckin() {
  loading.value = true
  try {
    const res = await checkinRecords(cq)
    checkinList.value = res.data.records || []
    checkinTotal.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

async function loadLearning() {
  loading.value = true
  try {
    const res = await learningRecords(lq)
    learningList.value = res.data.records || []
    learningTotal.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function onTab(name) {
  if (name === 'checkin') loadCheckin()
  else loadLearning()
}

async function doCheckin(row) {
  try {
    await selfCheckin(row.bookingId)
    ElMessage.success('签到成功，已生成学习记录')
    loadCheckinable()
    loadCheckin()
    loadLearning()
  } catch {
    // 失败提示已由响应拦截器统一弹出（如"不在签到时间窗口内"），此处不重复弹窗
  }
}

onMounted(() => {
  loadCheckinable()
  loadCheckin()
  loadLearning()
})

// keep-alive 缓存页重新进入时刷新（签到/学习记录实时性要求高）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  loadCheckinable()
  loadCheckin()
  loadLearning()
})
</script>
