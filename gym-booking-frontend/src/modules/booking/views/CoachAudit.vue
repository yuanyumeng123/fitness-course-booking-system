<template>
  <div class="page">
    <div class="page-head">
      <h2>预约审核</h2>
      <el-tag type="warning" effect="plain">待审核 {{ total }}</el-tag>
    </div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="状态">
          <el-select v-model="query.status" style="width: 140px" @change="search">
            <el-option label="待审核" value="PENDING" />
            <el-option label="已确认" value="CONFIRMED" />
            <el-option label="已驳回" value="REJECTED" />
            <el-option label="全部" value="" />
          </el-select>
        </el-form-item>
        <el-form-item label="会员/单号">
          <el-input v-model="query.keyword" placeholder="关键词" clearable style="width: 180px"
                    @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="list" border v-loading="loading">
        <el-table-column label="预约单号" prop="bookingNo" width="200" />
        <el-table-column label="会员" prop="memberName" width="100" />
        <el-table-column label="课程" prop="courseName" min-width="130" />
        <el-table-column label="上课时间" min-width="180">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
            <div class="muted">{{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookTime) }}</template>
        </el-table-column>
        <el-table-column label="会员备注" prop="remark" min-width="130" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="BOOKING_STATUS_TAG[row.status]" size="small">{{ row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="audit(row, true)">通过</el-button>
              <el-button link type="danger" @click="audit(row, false)">驳回</el-button>
            </template>
            <span v-else class="muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无待处理预约" />

      <el-pagination class="mt12" background layout="total, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum"
                     @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { manageBookings, auditBooking } from '@/api'
import { BOOKING_STATUS_TAG, fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ status: 'PENDING', keyword: '', pageNum: 1, pageSize: 10 })

async function load() {
  loading.value = true
  try {
    const res = await manageBookings(query)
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

async function audit(row, approved) {
  let value
  try {
    ;({ value } = await ElMessageBox.prompt(
      approved ? '确认通过该预约？可填写审核意见' : '请填写驳回原因（会员可见）',
      approved ? '审核通过' : '驳回预约',
      { inputPlaceholder: approved ? '例如：已确认，请按时到场' : '例如：该时段冲突，请改约',
        confirmButtonText: '确认', cancelButtonText: '取消' }
    ))
  } catch {
    return // 用户取消操作
  }
  await auditBooking({ bookingId: row.bookingId, approved, remark: value || '' })
  ElMessage.success(approved ? '已确认预约' : '已驳回预约，名额已释放')
  load()
}

onMounted(load)

// keep-alive 缓存页重新进入时刷新（待审列表实时性要求高）
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  load()
})

</script>
