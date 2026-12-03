<template>
  <div class="page">
    <div class="page-head">
      <h2>我的评价</h2>
      <el-tag type="warning" effect="plain">待评价 {{ pending.length }} 门</el-tag>
    </div>

    <div class="card mb16">
      <div class="bold mb12">待评价课程</div>
      <el-table :data="pending" border size="small">
        <el-table-column label="课程" prop="courseName" min-width="140" />
        <el-table-column label="上课时间" min-width="190">
          <template #default="{ row }">{{ fmtTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button type="primary" link @click="openEval(row)">去评价</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!pending.length" description="没有待评价的课程" :image-size="70" />
    </div>

    <div class="card">
      <div class="bold mb12">我提交的评价</div>
      <el-table :data="mine" border v-loading="loading">
        <el-table-column label="课程" prop="courseName" min-width="140" />
        <el-table-column label="我的评分" width="160">
          <template #default="{ row }">
            <el-rate :model-value="row.score" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="教练评分" width="160">
          <template #default="{ row }">
            <el-rate :model-value="row.coachScore" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价内容" prop="content" min-width="200" show-overflow-tooltip />
        <el-table-column label="教练回复" min-width="180">
          <template #default="{ row }">
            <span v-if="row.replyContent">{{ row.replyContent }}</span>
            <span v-else class="muted">暂未回复</span>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>
      <el-pagination class="mt12" background layout="total, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum"
                     @current-change="loadMine" />
    </div>

    <el-dialog v-model="evalVisible" title="课程评价" width="520px">
      <el-form label-width="90px">
        <el-form-item label="课程">{{ current?.courseName }}</el-form-item>
        <el-form-item label="课程评分"><el-rate v-model="form.score" /></el-form-item>
        <el-form-item label="教练评分"><el-rate v-model="form.coachScore" /></el-form-item>
        <el-form-item label="评价内容">
          <el-input v-model="form.content" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="匿名评价"><el-switch v-model="form.anonymous" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="evalVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { myEvaluations, pendingEvaluations, submitEvaluation } from '@/api'
import { fmtTime } from '@/shared/utils/format'

const loading = ref(false)
const pending = ref([])
const mine = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10 })

async function loadPending() {
  // 后端按"已完成且未评价"实时计算待评价清单，避免 myBookings 分页截断漏单
  const res = await pendingEvaluations()
  pending.value = res.data || []
}

async function loadMine() {
  loading.value = true
  try {
    // 使用后端按登录会员过滤的分页接口，避免全局分页 + 前端过滤导致自己的评价看不到
    const res = await myEvaluations(query)
    mine.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const evalVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const form = reactive({ bookingId: null, score: 5, coachScore: 5, content: '', anonymous: false })

function openEval(row) {
  current.value = row
  form.bookingId = row.bookingId
  form.score = 5
  form.coachScore = 5
  form.content = ''
  form.anonymous = false
  evalVisible.value = true
}

async function submit() {
  submitting.value = true
  try {
    await submitEvaluation({ ...form })
    ElMessage.success('评价提交成功')
    evalVisible.value = false
    loadPending()
    loadMine()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadPending()
  loadMine()
})

// keep-alive 缓存页重新进入时刷新（评价状态可能已在其他页面变化）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  loadPending()
  loadMine()
})
</script>
