<template>
  <div class="page">
    <div class="page-head">
      <h2>推荐权重配置</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增权重版本</el-button>
    </div>

    <el-alert class="mb16" type="info" show-icon :closable="false"
              title="多因素加权推荐算法的人工调整入口"
              description="推荐分值 = 偏好匹配×w1 + 行为相似×w2 + 时间吻合×w3 + 课程热度×w4 + 教练评分×w5，五项权重之和必须为 1.0。切换版本后推荐结果与推荐依据会立即变化，历史版本保留可回溯对比。" />

    <div class="card mb16">
      <div class="bold mb12">权重版本列表</div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column label="版本" prop="version" width="80" />
        <el-table-column label="配置名称" prop="configName" min-width="200" />
        <el-table-column label="偏好匹配" prop="preference" width="100" />
        <el-table-column label="行为相似" prop="behavior" width="100" />
        <el-table-column label="时间吻合" prop="time" width="100" />
        <el-table-column label="课程热度" prop="hot" width="100" />
        <el-table-column label="教练评分" prop="coach" width="100" />
        <el-table-column label="说明" prop="remark" min-width="200" show-overflow-tooltip />
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.active ? 'success' : 'info'">
              {{ row.active ? '生效中' : '未生效' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="row.active" @click="activate(row)">
              切换生效
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="bold mb12">权重分布对比（用于版本调优参考）</div>
      <div ref="chartRef" class="chart" style="height: 280px"></div>
    </div>

    <div class="card mt16">
      <div class="bold mb12">会员个性化权重（注册问卷推导，推荐时优先使用）</div>
      <el-alert class="mb12" type="success" show-icon :closable="false"
                title="新会员注册时填写问卷，系统按偏好/行为/时间三模块的作答强度推导专属权重；未填问卷的老会员仍使用上方生效的全局版本。" />
      <el-table :data="memberWeights" border v-loading="loading" size="small">
        <el-table-column label="会员账号" prop="username" min-width="130" />
        <el-table-column label="姓名" prop="realName" min-width="100" />
        <el-table-column label="偏好匹配 w1" prop="preference" width="110" align="center" />
        <el-table-column label="行为相似 w2" prop="behavior" width="110" align="center" />
        <el-table-column label="时间吻合 w3" prop="time" width="110" align="center" />
        <el-table-column label="课程热度 w4" prop="hot" width="110" align="center" />
        <el-table-column label="教练评分 w5" prop="coach" width="110" align="center" />
        <el-table-column label="合计" prop="sum" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" type="success">{{ Number(row.sum).toFixed(2) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="生成时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无填写问卷的会员" :image-size="60" />
        </template>
      </el-table>
    </div>

    <el-dialog v-model="visible" title="新增权重版本" width="560px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="配置名称" required>
          <el-input v-model="form.configName" maxlength="60" placeholder="例如：偏好强化配置" />
        </el-form-item>
        <el-form-item label="偏好匹配权重">
          <el-input-number v-model="form.preference" :min="0" :max="1" :step="0.05" :precision="2" />
        </el-form-item>
        <el-form-item label="行为相似权重">
          <el-input-number v-model="form.behavior" :min="0" :max="1" :step="0.05" :precision="2" />
        </el-form-item>
        <el-form-item label="时间吻合权重">
          <el-input-number v-model="form.time" :min="0" :max="1" :step="0.05" :precision="2" />
        </el-form-item>
        <el-form-item label="课程热度权重">
          <el-input-number v-model="form.hot" :min="0" :max="1" :step="0.05" :precision="2" />
        </el-form-item>
        <el-form-item label="教练评分权重">
          <el-input-number v-model="form.coach" :min="0" :max="1" :step="0.05" :precision="2" />
        </el-form-item>
        <el-form-item label="合计">
          <el-tag :type="Math.abs(sum - 1) < 0.0001 ? 'success' : 'danger'">
            当前合计 {{ sum.toFixed(2) }}（必须等于 1.00）
          </el-tag>
        </el-form-item>
        <el-form-item label="调优说明">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="立即生效">
          <el-switch v-model="form.activate" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="Math.abs(sum - 1) > 0.0001"
                   @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { listWeights, listMemberWeights, saveWeights, activateWeights } from '@/api'
import { fmtTime } from '@/shared/utils/format'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const memberWeights = ref([])
const chartRef = ref()
let chart = null

const visible = ref(false)
const form = reactive({
  configName: '', preference: 0.3, behavior: 0.2, time: 0.2, hot: 0.15, coach: 0.15,
  remark: '', activate: false
})

const sum = computed(() =>
  Number(form.preference) + Number(form.behavior) + Number(form.time) +
  Number(form.hot) + Number(form.coach))

async function load() {
  loading.value = true
  try {
    const [weightsRes, memberRes] = await Promise.all([listWeights(), listMemberWeights()])
    list.value = weightsRes.data || []
    memberWeights.value = memberRes.data || []
    await nextTick()
    drawChart()
  } finally {
    loading.value = false
  }
}

function drawChart() {
  if (!chartRef.value) return
  const versions = list.value.map((x) => x.version + (x.active ? '（生效）' : ''))
  const dims = [
    { key: 'preference', label: '偏好匹配' },
    { key: 'behavior', label: '行为相似' },
    { key: 'time', label: '时间吻合' },
    { key: 'hot', label: '课程热度' },
    { key: 'coach', label: '教练评分' }
  ]
  chart = chart || echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { bottom: 0 },
    grid: { left: 40, right: 20, top: 20, bottom: 50 },
    xAxis: { type: 'category', data: versions },
    yAxis: { type: 'value', max: 1 },
    series: dims.map((d) => ({
      name: d.label,
      type: 'bar',
      stack: 'w',
      data: list.value.map((x) => x[d.key]),
      emphasis: { focus: 'series' }
    }))
  })
}

function openCreate() {
  Object.assign(form, {
    configName: '', preference: 0.3, behavior: 0.2, time: 0.2, hot: 0.15, coach: 0.15,
    remark: '', activate: false
  })
  visible.value = true
}

async function save() {
  saving.value = true
  try {
    await saveWeights({ ...form })
    ElMessage.success('权重配置已保存' + (form.activate ? '并生效' : ''))
    visible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function activate(row) {
  try {
    await ElMessageBox.confirm(
      '确认切换到该权重版本？推荐结果与推荐依据将立即变化', '切换权重版本', { type: 'warning' })
  } catch {
    return // 用户取消操作
  }
  await activateWeights(row.configId)
  ElMessage.success('权重版本已生效')
  load()
}

watch(list, () => {
  if (chart) drawChart()
})

onMounted(load)
onBeforeUnmount(() => {
  if (chart) chart.dispose()
})
</script>
