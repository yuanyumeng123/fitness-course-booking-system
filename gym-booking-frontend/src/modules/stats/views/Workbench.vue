<template>
  <div class="page">
    <div class="page-head">
      <h2>教练工作台</h2>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="stat-grid mb16">
      <div class="stat-card">
        <div class="label">待审核预约</div>
        <div class="value warn">{{ data.pendingAudit ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">今日排期</div>
        <div class="value accent">{{ (data.todaySchedules || []).length }}</div>
      </div>
      <div class="stat-card">
        <div class="label">今日预计到课</div>
        <div class="value">{{ todayBooked }}</div>
      </div>
      <div class="stat-card">
        <div class="label">今日平均满员率</div>
        <div class="value success">{{ todayUtilization }}</div>
      </div>
    </div>

    <div class="card">
      <div class="page-head">
        <span class="bold">今日排期</span>
        <el-button link type="primary" @click="$router.push('/coach/schedules')">管理排期</el-button>
      </div>

      <el-table :data="data.todaySchedules || []" border v-loading="loading">
        <el-table-column label="时段" min-width="190">
          <template #default="{ row }">
            {{ hhmm(row.startTime) }} ~ {{ hhmm(row.endTime) }}
          </template>
        </el-table-column>
        <el-table-column label="课程" min-width="140">
          <template #default="{ row }">{{ courseName(row.courseId) }}</template>
        </el-table-column>
        <el-table-column label="场地" min-width="120">
          <template #default="{ row }">{{ venueName(row.venueId) }}</template>
        </el-table-column>
        <el-table-column label="已约/容量" width="130">
          <template #default="{ row }">
            <el-progress :percentage="rate(row)" :stroke-width="12"
                         :status="rate(row) >= 100 ? 'exception' : 'success'" />
          </template>
        </el-table-column>
        <el-table-column label="预约截止" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookingDeadline) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '开放预约' : '已关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push('/coach/audit')">审核</el-button>
            <el-button link type="success" @click="$router.push('/coach/checkin')">核销</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !(data.todaySchedules || []).length" description="今天没有排期" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { coachWorkbench, listCourses, listVenues } from '@/api'
import { fetchAllRecords } from '@/shared/utils/paging'
import { fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const data = ref({})
const courses = ref([])
const venues = ref([])

function courseName(id) {
  const c = courses.value.find((x) => x.courseId === id)
  return c ? c.courseName : '课程#' + id
}

function venueName(id) {
  const v = venues.value.find((x) => x.venueId === id)
  return v ? v.venueName : '场地#' + id
}

function rate(row) {
  if (!row.capacity) return 0
  return Math.min(100, Math.round(((row.bookedCount || 0) / row.capacity) * 100))
}

const todayBooked = computed(() =>
  (data.value.todaySchedules || []).reduce((s, x) => s + (x.bookedCount || 0), 0)
)

const todayUtilization = computed(() => {
  const list = data.value.todaySchedules || []
  const cap = list.reduce((s, x) => s + (x.capacity || 0), 0)
  if (!cap) return '-'
  const booked = list.reduce((s, x) => s + (x.bookedCount || 0), 0)
  return ((booked / cap) * 100).toFixed(1) + '%'
})

async function load() {
  loading.value = true
  try {
    // 课程名称解析需要完整课程列表，分页拉全避免首页截断后显示"课程#id"
    const [w, c, v] = await Promise.all([coachWorkbench(), fetchAllRecords(listCourses), listVenues()])
    data.value = w.data || {}
    courses.value = c
    venues.value = v.data || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>
