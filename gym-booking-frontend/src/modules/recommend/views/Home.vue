<template>
  <div class="page">
    <div class="page-head">
      <h2>推荐首页</h2>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="load">重新推荐</el-button>
    </div>

    <el-alert v-if="stats && !stats.hasPreference" class="mb16" type="warning" show-icon
              title="尚未设置训练偏好"
              description="设置训练目标、偏好时段与偏好教练后，推荐结果会更贴合你的需求">
      <template #default>
        <el-button type="primary" size="small" class="mt12" @click="$router.push('/preference')">
          去设置训练偏好
        </el-button>
      </template>
    </el-alert>

    <div class="stat-grid mb16">
      <div class="stat-card">
        <div class="label">累计预约</div>
        <div class="value accent">{{ stats?.totalBookings ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">已完成课程</div>
        <div class="value success">{{ stats?.finishedCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">已签到</div>
        <div class="value">{{ stats?.checkinCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">待评价</div>
        <div class="value warn">{{ stats?.pendingEvaluation ?? 0 }}</div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col v-for="(it, idx) in list" :key="it.courseId" :xs="24" :sm="12" :lg="8">
        <div class="card mb16 reco-card">
          <div class="reco-top">
            <div>
              <div class="reco-rank">TOP {{ idx + 1 }}</div>
              <div class="reco-name">{{ it.courseName }}</div>
              <div class="muted mt12">
                <el-tag size="small" effect="plain">{{ it.category }}</el-tag>
                <el-tag size="small" :type="DIFFICULTY_TAG[it.difficulty]" class="ml6">
                  {{ DIFFICULTY[it.difficulty] }}
                </el-tag>
                <span style="margin-left: 8px">{{ it.duration }} 分钟 · {{ it.calorie }} 千卡</span>
              </div>
            </div>
            <div class="reco-score">{{ Number(it.score).toFixed(3) }}</div>
          </div>

          <el-descriptions :column="2" size="small" class="mt12">
            <el-descriptions-item label="教练">{{ it.coachName }}</el-descriptions-item>
            <el-descriptions-item label="目标">{{ it.targetGoal }}</el-descriptions-item>
            <el-descriptions-item label="评分">{{ it.ratingAvg }}</el-descriptions-item>
            <el-descriptions-item label="热度">{{ it.hotScore }}</el-descriptions-item>
          </el-descriptions>

          <el-collapse class="mt12">
            <el-collapse-item :title="'推荐依据（' + (it.reasons ? it.reasons.length : 0) + ' 条）'">
              <div class="reco-reason">
                <div v-for="(r, i) in it.reasons" :key="i">· {{ r }}</div>
              </div>
            </el-collapse-item>
          </el-collapse>

          <div class="reco-actions">
            <el-button type="primary" size="small" :icon="Calendar" @click="openBooking(it)">
              立即预约
            </el-button>
            <el-button size="small" @click="$router.push('/courses/' + it.courseId)">课程详情</el-button>
            <el-button size="small" type="success" plain @click="feedback(it, 'ADOPT')">
              感兴趣
            </el-button>
            <el-button size="small" type="info" plain @click="feedback(it, 'REJECT')">
              不感兴趣
            </el-button>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-empty v-if="!loading && !list.length" description="暂无推荐结果" />

    <!-- 预约弹窗：先冲突预检，再提交 -->
    <el-dialog v-model="bookingVisible" title="选择开放时段并预约" width="680px">
      <div class="bold mb12">{{ current?.courseName }}</div>
      <el-table :data="current?.schedules || []" size="small" border>
        <el-table-column label="时段" min-width="200">
          <template #default="{ row }">
            {{ fmtTime(row.startTime) }} ~ {{ hhmm(row.endTime) }}
          </template>
        </el-table-column>
        <el-table-column label="场地" prop="venueName" width="130" />
        <el-table-column label="剩余名额" width="100">
          <template #default="{ row }">
            <el-tag :type="row.remaining > 0 ? 'success' : 'danger'" size="small">
              {{ row.remaining }} / {{ row.capacity }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span>{{ row.statusLabel || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="!row.bookable" @click="doPrecheck(row)">
              冲突预检
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-alert v-if="checkResult" class="mt12" :closable="false"
                :type="checkResult.pass ? 'success' : 'error'"
                :title="checkResult.pass ? '校验通过，可以提交预约' : '校验未通过：' + checkResult.hitRule"
                :description="checkResult.message" />

      <el-input v-model="remark" class="mt12" placeholder="备注（可选，如特殊需求）" />

      <template #footer>
        <el-button @click="bookingVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!checkResult || !checkResult.pass"
                   :loading="submitting" @click="doBooking">
          提交预约申请
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Calendar } from '@element-plus/icons-vue'
import { recommend, recommendFeedback, memberStats, precheck, createBooking } from '@/api'
import { DIFFICULTY, DIFFICULTY_TAG, fmtTime, hhmm } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const stats = ref(null)

const bookingVisible = ref(false)
const current = ref(null)
const checkResult = ref(null)
const checkedSchedule = ref(null)
const remark = ref('')
const submitting = ref(false)

async function load() {
  loading.value = true
  try {
    const [r1, r2] = await Promise.all([recommend(6), memberStats()])
    list.value = r1.data || []
    stats.value = r2.data
  } finally {
    loading.value = false
  }
}

function openBooking(item) {
  current.value = item
  checkResult.value = null
  checkedSchedule.value = null
  remark.value = ''
  bookingVisible.value = true
}

async function doPrecheck(row) {
  const res = await precheck(row.scheduleId)
  checkResult.value = res.data
  checkedSchedule.value = row.scheduleId
}

async function doBooking() {
  submitting.value = true
  try {
    await createBooking({ scheduleId: checkedSchedule.value, remark: remark.value })
    ElMessage.success('预约申请已提交，等待教练审核')
    bookingVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

async function feedback(item, type) {
  if (!item.logId) {
    ElMessage.warning('该推荐无留痕记录，无法反馈')
    return
  }
  await recommendFeedback({ logId: item.logId, feedback: type })
  ElMessage.success(type === 'ADOPT'
    ? '已记录，将提升同类推荐'
    : '已记录，该分类将不再推荐；如需恢复，可在「训练偏好」中移除该分类')
  load()
}

onMounted(load)
</script>

<style scoped>
.reco-card { height: 100%; }
.reco-top { display: flex; justify-content: space-between; align-items: flex-start; }
.reco-rank { font-size: 12px; color: #409eff; font-weight: 700; }
.reco-name { font-size: 17px; font-weight: 700; margin-top: 4px; }
.reco-actions { margin-top: 14px; display: flex; flex-wrap: wrap; gap: 8px; }
.ml6 { margin-left: 6px; }
</style>
