<template>
  <div class="page">
    <div class="page-head"><h2>操作日志</h2></div>

    <div class="card mb16">
      <el-form :inline="true" :model="query">
        <el-form-item label="模块">
          <el-select v-model="query.module" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号">
          <el-input v-model="query.username" placeholder="登录账号" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="结果">
          <el-select v-model="query.resultStatus" placeholder="全部" clearable style="width: 120px">
            <el-option label="成功" value="SUCCESS" />
            <el-option label="失败" value="FAIL" />
          </el-select>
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
        <el-table-column label="日志ID" prop="logId" width="90" />
        <el-table-column label="模块" prop="module" width="100" />
        <el-table-column label="操作" prop="operation" min-width="150" />
        <el-table-column label="账号" prop="username" width="110" />
        <el-table-column label="方法" prop="method" width="80" />
        <el-table-column label="请求地址" prop="requestUri" min-width="200" show-overflow-tooltip />
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.resultStatus === 'SUCCESS' ? 'success' : 'danger'">
              {{ row.resultStatus === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时(ms)" prop="costMs" width="100" />
        <el-table-column label="IP" prop="ip" width="140" />
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无日志记录" />

      <el-pagination class="mt12" background layout="total, sizes, prev, pager, next"
                     :total="total" v-model:current-page="query.pageNum"
                     v-model:page-size="query.pageSize" :page-sizes="[10, 20, 50]"
                     @current-change="load" @size-change="search" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { listLogs } from '@/api'
import { fmtTime } from '@/shared/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const range = ref([])
const modules = ['认证', '课程', '预约', '签到', '评价', '推荐', '权限', '统计']

const query = reactive({
  module: '', username: '', resultStatus: '', from: '', to: '', pageNum: 1, pageSize: 10
})

watch(range, (v) => {
  query.from = v && v[0] ? v[0] : ''
  query.to = v && v[1] ? v[1] : ''
})

async function load() {
  loading.value = true
  try {
    const res = await listLogs(query)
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
  query.module = ''
  query.username = ''
  query.resultStatus = ''
  range.value = []
  query.from = ''
  query.to = ''
  search()
}

onMounted(load)
</script>
