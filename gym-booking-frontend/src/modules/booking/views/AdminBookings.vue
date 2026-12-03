<template>
  <div class="page">
    <div class="page-head"><h2>预约管理</h2></div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="单号/会员" clearable style="width: 180px"
                    @keyup.enter="search" />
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
        <el-table-column label="会员" prop="memberName" width="100" />
        <el-table-column label="课程" prop="courseName" min-width="130" />
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="上课时间" min-width="180">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
            <div class="muted">{{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="BOOKING_STATUS_TAG[row.status]" size="small">{{ row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookTime) }}</template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无预约数据" />

      <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum"
                     v-model:page-size="query.pageSize" :page-sizes="[10, 20, 50]"
                     @current-change="load" @size-change="search" />
    </div>
  </div>
</template>

<script setup>
import { onActivated, onMounted, reactive, ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { manageBookings } from '@/api'
import { BOOKING_STATUS_TAG, fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const range = ref([])

const query = reactive({ status: '', keyword: '', from: '', to: '', pageNum: 1, pageSize: 10 })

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

function reset() {
  query.status = ''
  query.keyword = ''
  range.value = []
  query.from = ''
  query.to = ''
  search()
}

onMounted(load)

// keep-alive 缓存页重新进入时刷新列表
let firstActivation = true
onActivated(() => {
  if (firstActivation) {
    firstActivation = false
    return
  }
  load()
})

</script>
