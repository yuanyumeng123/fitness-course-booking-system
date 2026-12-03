<template>
  <div class="page" v-loading="loading">
    <el-page-header class="mb16" @back="$router.back()">
      <template #content><span class="bold">课程详情</span></template>
    </el-page-header>

    <div class="card mb16" v-if="course">
      <div class="detail-head">
        <div>
          <div class="detail-name">{{ course.courseName }}</div>
          <div class="muted mt12">
            <el-tag size="small" effect="plain">{{ course.category }}</el-tag>
            <el-tag size="small" :type="DIFFICULTY_TAG[course.difficulty]" class="ml6">
              {{ course.difficultyLabel || DIFFICULTY[course.difficulty] }}
            </el-tag>
            <span class="ml6 muted">编号 {{ course.courseCode }}</span>
          </div>
        </div>
        <div style="text-align: right">
          <el-rate :model-value="Number(course.ratingAvg)" disabled show-score
                   :score-template="String(course.ratingAvg)" />
          <div class="muted mt12">{{ course.ratingCount }} 人评价 · 热度 {{ course.hotScore }}</div>
        </div>
      </div>

      <el-descriptions :column="3" border class="mt16">
        <el-descriptions-item label="授课教练">{{ course.coachName }}</el-descriptions-item>
        <el-descriptions-item label="场地">{{ course.venueName }}</el-descriptions-item>
        <el-descriptions-item label="训练目标">{{ course.targetGoal }}</el-descriptions-item>
        <el-descriptions-item label="时长">{{ course.duration }} 分钟</el-descriptions-item>
        <el-descriptions-item label="预计消耗">{{ course.calorie }} 千卡</el-descriptions-item>
        <el-descriptions-item label="课堂容量">{{ course.capacity }} 人</el-descriptions-item>
      </el-descriptions>

      <div class="mt12 muted">课程简介：{{ course.description || '暂无' }}</div>
    </div>

    <div class="card">
      <div class="page-head"><h2>开放时段</h2>
        <span class="muted">预约前系统会自动进行场地/教练/时间/名额冲突校验</span>
      </div>

      <el-table :data="schedules" border size="small">
        <el-table-column label="时段" min-width="210">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
            <span class="muted">（{{ weekdayOf(row.startTime) }}）</span>
          </template>
        </el-table-column>
        <el-table-column label="场地" prop="venueName" width="130" />
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="名额" width="110">
          <template #default="{ row }">
            <el-tag :type="row.remaining > 0 ? 'success' : 'danger'" size="small">
              余 {{ row.remaining }} / {{ row.capacity }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="预约截止" width="150">
          <template #default="{ row }">{{ fmtTime(row.bookingDeadline) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ row.statusLabel || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link :disabled="!row.bookable" @click="openBooking(row)">
              预约
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!schedules.length" description="该课程暂无开放时段" />
    </div>

    <el-dialog v-model="visible" title="预约确认" width="520px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="课程">{{ course?.courseName }}</el-descriptions-item>
        <el-descriptions-item label="时段">
          {{ fmtTime(current?.startTime) }} ~ {{ hhmm(current?.endTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="场地">{{ current?.venueName }}</el-descriptions-item>
        <el-descriptions-item label="教练">{{ current?.coachName }}</el-descriptions-item>
      </el-descriptions>

      <el-alert class="mt12" v-if="check" :closable="false"
                :type="check.pass ? 'success' : 'error'"
                :title="check.pass ? '冲突校验通过' : '冲突校验未通过（' + check.hitRule + '）'"
                :description="check.message" />
      <div v-else class="mt12"><el-button link type="primary" @click="runPrecheck">执行冲突预检</el-button></div>

      <el-input v-model="remark" class="mt12" placeholder="备注（可选）" />

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!check || !check.pass" :loading="submitting"
                   @click="submit">确认预约</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onActivated, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCourse, getCourseSchedules, precheck, createBooking } from '@/api'
import { DIFFICULTY, DIFFICULTY_TAG, fmtTime, hhmm, weekdayOf } from '@/shared/utils/format'

const route = useRoute()

const loading = ref(false)
const course = ref(null)
const schedules = ref([])

const visible = ref(false)
const current = ref(null)
const check = ref(null)
const remark = ref('')
const submitting = ref(false)

async function load() {
  // 始终从当前路由取课程 id：该页面被 keep-alive 缓存，/courses/1 → /courses/2 复用实例
  const id = route.params.id
  loading.value = true
  try {
    const [c, s] = await Promise.all([getCourse(id), getCourseSchedules(id)])
    course.value = c.data
    schedules.value = s.data || []
  } finally {
    loading.value = false
  }
}

async function openBooking(row) {
  current.value = row
  check.value = null
  remark.value = ''
  visible.value = true
  await runPrecheck()
}

async function runPrecheck() {
  const res = await precheck(current.value.scheduleId)
  check.value = res.data
}

async function submit() {
  submitting.value = true
  try {
    await createBooking({ scheduleId: current.value.scheduleId, remark: remark.value })
    ElMessage.success('预约申请已提交，等待教练审核')
    visible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(load)

// keep-alive 缓存实例被复用时：路由参数变化（课程 1 → 课程 2）重新加载；
// 从其他页面返回同一详情页时（onActivated）刷新数据，避免展示陈旧名额
watch(() => route.params.id, (val, old) => {
  if (val && val !== old) load()
})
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
.detail-head { display: flex; justify-content: space-between; }
.detail-name { font-size: 22px; font-weight: 700; }
.ml6 { margin-left: 6px; }
</style>
