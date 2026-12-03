<template>
  <div class="page">
    <div class="page-head">
      <h2>训练偏好</h2>
      <span class="muted">偏好会影响多因素推荐中的"偏好匹配"与"时间吻合"两项因素权重</span>
    </div>

    <div class="card" v-loading="loading">
      <el-form :model="form" label-width="130px" style="max-width: 720px">
        <el-form-item label="训练目标">
          <el-select v-model="form.goal" placeholder="请选择" style="width: 220px">
            <el-option v-for="g in GOALS" :key="g" :label="g" :value="g" />
          </el-select>
        </el-form-item>

        <el-form-item label="运动水平">
          <el-radio-group v-model="form.level">
            <el-radio-button :value="1">入门</el-radio-button>
            <el-radio-button :value="2">进阶</el-radio-button>
            <el-radio-button :value="3">高级</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="偏好课程分类">
          <el-select v-model="form.likeCategories" multiple placeholder="可多选" style="width: 340px">
            <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>

        <el-form-item label="不感兴趣分类">
          <el-select v-model="form.dislikeCategories" multiple placeholder="可多选" style="width: 340px">
            <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>

        <el-form-item label="偏好时段">
          <el-select v-model="form.preferTimeSlot" placeholder="请选择" style="width: 240px">
            <el-option v-for="t in TIME_SLOTS" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="偏好上课星期">
          <el-checkbox-group v-model="form.preferDays">
            <el-checkbox v-for="d in DAYS" :key="d" :value="d">{{ d }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>

        <el-form-item label="偏好教练">
          <el-select v-model="form.preferCoachId" placeholder="可不选" clearable style="width: 240px">
            <el-option v-for="c in coaches" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="强度偏好">
          <el-select v-model="form.caloriePref" placeholder="请选择" style="width: 240px">
            <el-option v-for="c in CALORIE_PREFS" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="save">保存偏好</el-button>
          <el-button @click="load">恢复</el-button>
          <el-button link type="primary" @click="$router.push('/home')">查看推荐效果</el-button>
        </el-form-item>
      </el-form>

      <el-alert type="info" :closable="false"
                title="演示环境按最小必要原则采集偏好数据，仅用于推荐计算，不涉及与业务无关的个人信息" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getPreference, savePreference, listCoaches } from '@/api'
import { CATEGORIES, CALORIE_PREFS, GOALS, TIME_SLOTS } from '@/shared/utils/format'

const DAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

const loading = ref(false)
const saving = ref(false)
const coaches = ref([])

const form = reactive({
  goal: '', level: 1, likeCategories: [], dislikeCategories: [],
  preferTimeSlot: '', preferDays: [], preferCoachId: null, caloriePref: ''
})

async function load() {
  loading.value = true
  try {
    const [p, c] = await Promise.all([getPreference(), listCoaches()])
    const d = p.data || {}
    form.goal = d.goal || ''
    form.level = d.level || 1
    form.likeCategories = d.likeCategories || []
    form.dislikeCategories = d.dislikeCategories || []
    form.preferTimeSlot = d.preferTimeSlot || ''
    form.preferDays = d.preferDays || []
    form.preferCoachId = d.preferCoachId || null
    form.caloriePref = d.caloriePref || ''

    // 教练下拉直接取在岗教练列表，避免从课程列表反推导致未开课教练缺失
    coaches.value = (c.data || []).map((x) => ({ id: x.userId, name: x.realName }))
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await savePreference({ ...form })
    ElMessage.success('偏好已保存，推荐结果将随之更新')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
