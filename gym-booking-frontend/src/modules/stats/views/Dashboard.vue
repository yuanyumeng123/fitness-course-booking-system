<template>
  <div class="page">
    <div class="page-head">
      <h2>运营看板</h2>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <!-- 加载失败显式提示，避免接口异常时页面呈现为"全部为 0"的误导性状态 -->
    <el-alert v-if="loadError" class="mb16" type="error" show-icon :closable="false"
              title="统计数据加载失败，请稍后重试">
      <el-button type="primary" size="small" @click="load">重新加载</el-button>
    </el-alert>

    <div class="stat-grid mb16">
      <div class="stat-card">
        <div class="label">注册会员</div>
        <div class="value accent">{{ ov.memberCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">在岗教练</div>
        <div class="value">{{ ov.coachCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">课程数 / 时段数</div>
        <div class="value">{{ ov.courseCount ?? 0 }} / {{ ov.scheduleCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">预约总量</div>
        <div class="value accent">{{ ov.bookingTotal ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">待审核</div>
        <div class="value warn">{{ ov.bookingPending ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">已确认 / 已完成</div>
        <div class="value success">{{ ov.bookingConfirmed ?? 0 }} / {{ ov.bookingFinished ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="label">核销率</div>
        <div class="value">{{ percent(ov.checkinRate) }}</div>
      </div>
      <div class="stat-card">
        <div class="label">课程平均评分</div>
        <div class="value warn">{{ ov.avgScore ?? '-' }}</div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="16">
        <div class="card mb16">
          <div class="bold mb12">预约趋势（近 14 天）</div>
          <div ref="trendRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="8">
        <div class="card mb16">
          <div class="bold mb12">课程分类分布</div>
          <div ref="categoryRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="12">
        <div class="card mb16">
          <div class="bold mb12">
            利用率统计
            <el-radio-group v-model="dimension" size="small" class="ml8" @change="loadUtilization">
              <el-radio-button value="VENUE">场地</el-radio-button>
              <el-radio-button value="COACH">教练</el-radio-button>
              <el-radio-button value="COURSE">课程</el-radio-button>
            </el-radio-group>
          </div>
          <div ref="utilRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="12">
        <div class="card mb16">
          <div class="bold mb12">评分分布</div>
          <div ref="scoreRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :span="24">
        <div class="card">
          <div class="bold mb12">利用率明细（Top）</div>
          <el-table :data="utilization" border size="small" max-height="260">
            <el-table-column label="维度" prop="dimension" width="100" />
            <el-table-column label="对象" prop="targetName" min-width="150" />
            <el-table-column label="时段数" prop="scheduleCount" width="90" />
            <el-table-column label="总容量" prop="capacityTotal" width="100" />
            <el-table-column label="已约" prop="bookedTotal" width="90" />
            <el-table-column label="利用率" min-width="180">
              <template #default="{ row }">
                <el-progress :percentage="Math.round(row.utilization * 100)"
                             :status="row.utilization >= 0.8 ? 'warning' : 'success'" />
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { statsOverview, statsTrend, statsCategory, statsScore, statsUtilization } from '@/api'
import { percent } from '@/shared/utils/format'

const ov = ref({})
const utilization = ref([])
const dimension = ref('VENUE')
const loadError = ref(false)

const trendRef = ref()
const categoryRef = ref()
const utilRef = ref()
const scoreRef = ref()
let charts = []

function initChart(el, option) {
  if (!el) return null
  // 复用已有实例，避免"刷新"按钮对同一 DOM 重复 init 造成孤儿实例累积
  const existing = echarts.getInstanceByDom(el)
  const ins = existing || echarts.init(el)
  if (!existing) charts.push(ins)
  ins.setOption(option)
  return ins
}

async function load() {
  loadError.value = false
  try {
    const res = await statsOverview()
    ov.value = res.data || {}
    await Promise.all([drawTrend(), drawCategory(), drawScore(), loadUtilization()])
  } catch (e) {
    // 拦截器已弹出具体错误提示，这里只负责呈现页面级错误态
    loadError.value = true
  }
}

async function drawTrend() {
  const res = await statsTrend(14)
  const days = (res.data || []).map((x) => x.day.slice(5))
  const counts = (res.data || []).map((x) => x.count)
  initChart(trendRef.value, {
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: days, boundaryGap: false },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{
      name: '预约量', type: 'line', smooth: true, data: counts,
      areaStyle: { opacity: 0.18 }, itemStyle: { color: '#409eff' }
    }]
  })
}

async function drawCategory() {
  const res = await statsCategory()
  initChart(categoryRef.value, {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie', radius: ['42%', '68%'], center: ['50%', '45%'],
      data: res.data || [],
      label: { formatter: '{b} {c}' }
    }]
  })
}

async function drawScore() {
  const res = await statsScore()
  initChart(scoreRef.value, {
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: (res.data || []).map((x) => x.star) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{
      name: '评价数', type: 'bar', barWidth: '46%', data: (res.data || []).map((x) => x.count),
      itemStyle: { color: '#e6a23c', borderRadius: [4, 4, 0, 0] }
    }]
  })
}

async function loadUtilization() {
  const res = await statsUtilization({ dimension: dimension.value })
  utilization.value = res.data || []
  const names = utilization.value.map((x) => x.targetName)
  const vals = utilization.value.map((x) => Math.round(x.utilization * 100))
  const el = utilRef.value
  if (!el) return
  const existing = echarts.getInstanceByDom(el)
  const ins = existing || echarts.init(el)
  if (!existing) charts.push(ins)
  ins.setOption({
    tooltip: { trigger: 'axis', formatter: '{b}<br/>利用率 {c}%' },
    grid: { left: 90, right: 40, top: 20, bottom: 30 },
    xAxis: { type: 'value', max: 100, axisLabel: { formatter: '{value}%' } },
    yAxis: { type: 'category', data: names, inverse: true },
    series: [{
      type: 'bar', data: vals, barWidth: '52%',
      itemStyle: {
        color: (p) => (p.value >= 80 ? '#f56c6c' : p.value >= 50 ? '#e6a23c' : '#67c23a'),
        borderRadius: [0, 4, 4, 0]
      },
      label: { show: true, position: 'right', formatter: '{c}%' }
    }]
  })
}

function onResize() {
  charts.forEach((c) => c.resize())
}

onMounted(async () => {
  await load()
  await nextTick()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  charts.forEach((c) => c.dispose())
  charts = []
})
</script>

<style scoped>
.ml8 { margin-left: 8px; }
</style>
