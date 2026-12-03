<template>
  <div class="page">
    <div class="page-head">
      <h2>评价回复</h2>
      <span class="muted">仅展示本人所授课程的评价，回复内容会员可见</span>
    </div>

    <div class="card">
      <el-table :data="list" border v-loading="loading">
        <el-table-column label="课程" prop="courseName" min-width="130" />
        <el-table-column label="会员" width="100">
          <template #default="{ row }">
            {{ row.anonymous ? '匿名会员' : row.memberName }}
          </template>
        </el-table-column>
        <el-table-column label="课程评分" width="150">
          <template #default="{ row }"><el-rate :model-value="row.score" disabled size="small" /></template>
        </el-table-column>
        <el-table-column label="教练评分" width="150">
          <template #default="{ row }"><el-rate :model-value="row.coachScore" disabled size="small" /></template>
        </el-table-column>
        <el-table-column label="评价内容" prop="content" min-width="210" show-overflow-tooltip />
        <el-table-column label="我的回复" min-width="180">
          <template #default="{ row }">
            <span v-if="row.replyContent">{{ row.replyContent }}</span>
            <span v-else class="muted">待回复</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReply(row)">
              {{ row.replyContent ? '修改回复' : '回复' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="mt12" background layout="total, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum" @current-change="load" />
    </div>

    <el-dialog v-model="visible" title="回复评价" width="520px">
      <div class="reco-reason mb12">{{ current?.content || '（无评价内容）' }}</div>
      <el-input v-model="replyText" type="textarea" :rows="4" maxlength="500" show-word-limit
                placeholder="回复内容，例如：感谢反馈，下次会增加拉伸环节" />
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listEvaluations, replyEvaluation } from '@/api'
import { useUserStore } from '@/shared/store/user'

const store = useUserStore()
const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, coachId: store.user?.userId })

const visible = ref(false)
const saving = ref(false)
const current = ref(null)
const replyText = ref('')

async function load() {
  loading.value = true
  try {
    const res = await listEvaluations(query)
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function openReply(row) {
  current.value = row
  replyText.value = row.replyContent || ''
  visible.value = true
}

async function submit() {
  saving.value = true
  try {
    await replyEvaluation({ evaluationId: current.value.evaluationId, content: replyText.value })
    ElMessage.success('回复已提交')
    visible.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
