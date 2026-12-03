<template>
  <div class="page">
    <div class="page-head">
      <h2>课程管理</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增课程</el-button>
    </div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="课程名/教练" clearable style="width: 180px"
                    @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.category" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="statusFilter" placeholder="全部" clearable style="width: 120px">
            <el-option label="已上架" :value="1" />
            <el-option label="已下架" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="filtered" border v-loading="loading">
        <el-table-column label="编号" prop="courseCode" width="110" />
        <el-table-column label="课程名称" prop="courseName" min-width="140" />
        <el-table-column label="分类" prop="category" width="90" />
        <el-table-column label="难度" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="DIFFICULTY_TAG[row.difficulty]">
              {{ row.difficultyLabel || DIFFICULTY[row.difficulty] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="教练" prop="coachName" width="100" />
        <el-table-column label="场地" prop="venueName" width="120" />
        <el-table-column label="时长/消耗" width="120">
          <template #default="{ row }">{{ row.duration }}分 / {{ row.calorie }}kcal</template>
        </el-table-column>
        <el-table-column label="容量" prop="capacity" width="80" />
        <el-table-column label="评分" width="110">
          <template #default="{ row }">{{ row.ratingAvg }}（{{ row.ratingCount }}）</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '已上架' : '已下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="toggle(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                     :total="filteredList.length" v-model:current-page="pageNum"
                     v-model:page-size="pageSize" :page-sizes="[10, 20, 50]" />
    </div>

    <el-dialog v-model="visible" :title="editId ? '编辑课程' : '新增课程'" width="680px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="课程名称" prop="courseName" required>
            <el-input v-model="form.courseName" maxlength="80" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="课程分类" prop="category" required>
            <el-select v-model="form.category" style="width: 100%">
              <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
            </el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="难度" prop="difficulty" required>
            <el-select v-model="form.difficulty" style="width: 100%">
              <el-option v-for="(v, k) in DIFFICULTY" :key="k" :label="v" :value="Number(k)" />
            </el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="时长(分钟)" prop="duration" required>
            <el-input-number v-model="form.duration" :min="10" :max="180" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="预计消耗(kcal)">
            <el-input-number v-model="form.calorie" :min="50" :max="1200" :step="10" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="训练目标">
            <el-select v-model="form.targetGoal" style="width: 100%">
              <el-option v-for="g in GOALS" :key="g" :label="g" :value="g" />
            </el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="授课教练" prop="coachId" required>
            <el-select v-model="form.coachId" style="width: 100%">
              <el-option v-for="c in coaches" :key="c.id" :label="c.name" :value="c.id" />
            </el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="场地" prop="venueId" required>
            <el-select v-model="form.venueId" style="width: 100%">
              <el-option v-for="v in venues" :key="v.venueId" :label="v.venueName" :value="v.venueId" />
            </el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="容量" prop="capacity" required>
            <el-input-number v-model="form.capacity" :min="1" :max="200" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="价格">
            <el-input-number v-model="form.price" :min="0" :precision="2" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="课程简介">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500"
                      show-word-limit /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { listCourses, listVenues, listCoaches, createCourse, updateCourse, changeCourseStatus } from '@/api'
import { fetchAllRecords } from '@/shared/utils/paging'
import { CATEGORIES, DIFFICULTY, DIFFICULTY_TAG, GOALS } from '@/shared/utils/format'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const venues = ref([])
const coaches = ref([])
const statusFilter = ref(null)
const pageNum = ref(1)
const pageSize = ref(10)

const query = reactive({ keyword: '', category: '', pageNum: 1, pageSize: 50 })

// 状态筛选在前端执行：filteredList 为筛选后的完整数据（用于计算总数），
// filtered 为当前页切片，分页组件的 total 必须取筛选后总数而非切片长度
const filteredList = computed(() => {
  if (statusFilter.value === null || statusFilter.value === '') {
    return list.value
  }
  return list.value.filter((x) => x.status === statusFilter.value)
})

const filtered = computed(() => {
  const start = (pageNum.value - 1) * pageSize.value
  return filteredList.value.slice(start, start + pageSize.value)
})

// 切换状态筛选后结果集变小，回到第一页避免停留在空页
watch(statusFilter, () => {
  pageNum.value = 1
})

async function load() {
  loading.value = true
  try {
    // 管理端本地筛选/分页需要完整数据，分页拉全避免超过首页条数后被截断
    const [c, v, coachList] = await Promise.all([
      fetchAllRecords(listCourses, { keyword: query.keyword, category: query.category }),
      listVenues(),
      listCoaches()
    ])
    list.value = c
    venues.value = v.data || []
    // 教练下拉直接取在岗教练列表，保证未开课的教练也能被选为授课教练
    coaches.value = (coachList.data || []).map((x) => ({ id: x.userId, name: x.realName }))
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  load()
}

const visible = ref(false)
const editId = ref(null)
const formRef = ref()
const form = reactive({
  courseName: '', category: '', difficulty: 1, duration: 60, calorie: 300,
  targetGoal: '', coachId: null, venueId: null, capacity: 20, price: 0, description: ''
})

// 必填项校验规则：仅写 required 属性 Element Plus 不会执行校验，必须绑定 prop + rules
const rules = {
  courseName: [{ required: true, message: '请输入课程名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择课程分类', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  duration: [{ required: true, message: '请填写课程时长', trigger: 'change' }],
  coachId: [{ required: true, message: '请选择授课教练', trigger: 'change' }],
  venueId: [{ required: true, message: '请选择场地', trigger: 'change' }],
  capacity: [{ required: true, message: '请填写开放容量', trigger: 'change' }]
}

function openCreate() {
  editId.value = null
  Object.assign(form, {
    courseName: '', category: CATEGORIES[0], difficulty: 1, duration: 60, calorie: 300,
    targetGoal: GOALS[0], coachId: coaches.value[0]?.id || null,
    venueId: venues.value[0]?.venueId || null, capacity: 20, price: 0, description: ''
  })
  visible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function openEdit(row) {
  editId.value = row.courseId
  Object.assign(form, {
    courseName: row.courseName, category: row.category, difficulty: row.difficulty,
    duration: row.duration, calorie: row.calorie, targetGoal: row.targetGoal,
    coachId: row.coachId, venueId: row.venueId, capacity: row.capacity,
    price: row.price ?? 0, description: row.description
  })
  visible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

async function save() {
  // 表单校验不通过时阻断提交，避免空值直接打到后端报错
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await updateCourse(editId.value, { ...form })
      ElMessage.success('课程已更新')
    } else {
      await createCourse({ ...form })
      ElMessage.success('课程已创建')
    }
    visible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? '确认上架该课程？' : '确认下架该课程？下架后会员不可再预约新时段',
      '提示', { type: 'warning' })
  } catch {
    return // 用户取消操作
  }
  await changeCourseStatus(row.courseId, next)
  ElMessage.success(next === 1 ? '课程已上架' : '课程已下架')
  load()
}

onMounted(load)
</script>
