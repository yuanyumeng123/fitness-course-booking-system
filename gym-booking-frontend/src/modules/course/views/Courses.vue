<template>
  <div class="page">
    <div class="page-head"><h2>课程中心</h2></div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="课程名 / 教练" clearable style="width: 180px"
                    @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.category" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="query.difficulty" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="(v, k) in DIFFICULTY" :key="k" :label="v" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="训练目标">
          <el-select v-model="query.targetGoal" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="g in GOALS" :key="g" :label="g" :value="g" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-select v-model="query.sortField" style="width: 140px">
            <el-option label="热度优先" value="hot_score" />
            <el-option label="评分优先" value="rating_avg" />
            <el-option label="最新上架" value="create_time" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="c in list" :key="c.courseId" :xs="24" :sm="12" :lg="8">
        <div class="card mb16 course-card" @click="$router.push('/courses/' + c.courseId)">
          <div class="course-top">
            <div class="course-name">{{ c.courseName }}</div>
            <el-rate :model-value="Number(c.ratingAvg)" disabled size="small" />
          </div>
          <div class="muted mt12">
            <el-tag size="small" effect="plain">{{ c.category }}</el-tag>
            <el-tag size="small" :type="DIFFICULTY_TAG[c.difficulty]" class="ml6">
              {{ c.difficultyLabel || DIFFICULTY[c.difficulty] }}
            </el-tag>
            <span style="margin-left: 8px">{{ c.duration }} 分钟 · {{ c.calorie }} 千卡</span>
          </div>
          <div class="muted mt12">教练：{{ c.coachName }} · 场地：{{ c.venueName }}</div>
          <div class="muted mt12">目标：{{ c.targetGoal }} · 容量 {{ c.capacity }} 人</div>
          <div v-if="c.nextSchedule" class="next-slot mt12">
            最近可约：{{ fmtTime(c.nextSchedule.startTime) }}
            <el-tag size="small" type="success" class="ml6">
              余 {{ c.nextSchedule.remaining }} 位
            </el-tag>
          </div>
          <el-button class="mt12" type="primary" plain size="small" style="width: 100%">
            查看详情与时段
          </el-button>
        </div>
      </el-col>
    </el-row>

    <el-empty v-if="!loading && !list.length" description="没有符合条件的课程" />

    <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                   :total="total" v-model:current-page="query.pageNum"
                   v-model:page-size="query.pageSize"
                   :page-sizes="[6, 9, 12, 24]" @current-change="load"
                   @size-change="search" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { listCourses } from '@/api'
import { CATEGORIES, DIFFICULTY, DIFFICULTY_TAG, GOALS, fmtTime } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)

const query = reactive({
  keyword: '', category: '', difficulty: null, targetGoal: '',
  sortField: 'hot_score', sortOrder: 'desc', pageNum: 1, pageSize: 9
})

async function load() {
  loading.value = true
  try {
    const res = await listCourses(query)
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
  query.keyword = ''
  query.category = ''
  query.difficulty = null
  query.targetGoal = ''
  query.sortField = 'hot_score'
  search()
}

onMounted(load)
</script>

<style scoped>
.course-card { cursor: pointer; transition: box-shadow 0.2s; }
.course-card:hover { box-shadow: 0 4px 16px rgba(64, 158, 255, 0.25); }
.course-top { display: flex; justify-content: space-between; align-items: center; }
.course-name { font-size: 16px; font-weight: 700; }
.next-slot { color: #409eff; font-size: 13px; }
.ml6 { margin-left: 6px; }
</style>
