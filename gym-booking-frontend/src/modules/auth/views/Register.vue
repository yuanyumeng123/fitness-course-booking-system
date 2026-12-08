<template>
  <div class="register-wrap">
    <div class="register-card">
      <div class="login-title">
        <h1>会员注册</h1>
        <p class="muted">填写基本信息与训练偏好问卷，提交后需管理员审核通过方可登录</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" label-position="top">
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" placeholder="4-20 位字母、数字或下划线" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="请输入真实姓名" :prefix-icon="Postcard" clearable />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="选填，用于通知与找回" :prefix-icon="Iphone" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="8-32 位，须包含字母和数字"
                    :prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="请再次输入密码"
                    :prefix-icon="Lock" show-password />
        </el-form-item>

        <el-divider content-position="left">训练偏好问卷（15 题，用于为您生成个性化推荐）</el-divider>
        <el-alert type="info" :closable="false" show-icon class="survey-tip"
                  title="问卷答案将作为推荐算法的输入，请按真实情况填写" />

        <!-- 模块 A 偏好匹配 -->
        <div class="survey-section">
          <div class="survey-section-title">一、偏好匹配</div>
          <el-form-item label="A1. 您的首要健身目标？（单选）" prop="questionnaire.a1Goal">
            <el-select v-model="form.questionnaire.a1Goal" placeholder="请选择" style="width:100%">
              <el-option v-for="o in opts.a1Goal" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="A2. 您偏好的训练形式？（可多选，最多 2 项）" prop="questionnaire.a2Types">
            <el-checkbox-group v-model="form.questionnaire.a2Types" :max="2">
              <el-checkbox v-for="o in opts.a2Types" :key="o.value" :value="o.value">{{ o.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
          <el-form-item label="A3. 您期望的训练强度？（单选）" prop="questionnaire.a3Intensity">
            <el-radio-group v-model="form.questionnaire.a3Intensity">
              <el-radio v-for="o in opts.a3Intensity" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="A4. 您偏好的训练氛围？（单选）" prop="questionnaire.a4Env">
            <el-radio-group v-model="form.questionnaire.a4Env">
              <el-radio v-for="o in opts.a4Env" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="A5. 您最想改善的部位？（可多选）" prop="questionnaire.a5Parts">
            <el-checkbox-group v-model="form.questionnaire.a5Parts">
              <el-checkbox v-for="o in opts.a5Parts" :key="o.value" :value="o.value">{{ o.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
        </div>

        <!-- 模块 B 行为相似 -->
        <div class="survey-section">
          <div class="survey-section-title">二、行为习惯</div>
          <el-form-item label="B1. 您的职业性质？（单选）" prop="questionnaire.b1Job">
            <el-select v-model="form.questionnaire.b1Job" placeholder="请选择" style="width:100%">
              <el-option v-for="o in opts.b1Job" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="B2. 您每周可训练的次数？（单选）" prop="questionnaire.b2Frequency">
            <el-radio-group v-model="form.questionnaire.b2Frequency">
              <el-radio v-for="o in opts.b2Frequency" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="B3. 您目前的健身经验？（单选）" prop="questionnaire.b3Experience">
            <el-radio-group v-model="form.questionnaire.b3Experience">
              <el-radio v-for="o in opts.b3Experience" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="B4. 以下哪些习惯符合您？（可多选）" prop="questionnaire.b4Habits">
            <el-checkbox-group v-model="form.questionnaire.b4Habits" :max="5"
                               @change="onExclusive(form.questionnaire.b4Habits, 'none')">
              <el-checkbox v-for="o in opts.b4Habits" :key="o.value" :value="o.value">{{ o.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
          <el-form-item label="B5. 您是否有以下身体限制？（可多选，心血管问题将排除高强度课程）" prop="questionnaire.b5Limits">
            <el-checkbox-group v-model="form.questionnaire.b5Limits" :max="5"
                               @change="onExclusive(form.questionnaire.b5Limits, 'none')">
              <el-checkbox v-for="o in opts.b5Limits" :key="o.value" :value="o.value">{{ o.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
        </div>

        <!-- 模块 C 时间吻合 -->
        <div class="survey-section">
          <div class="survey-section-title">三、时间吻合</div>
          <el-form-item label="C1. 您通常能到店的时段？（可多选，建议勾选 2-3 项）" prop="questionnaire.c1Slots">
            <el-checkbox-group v-model="form.questionnaire.c1Slots" :min="1" :max="3">
              <el-checkbox v-for="o in opts.c1Slots" :key="o.value" :value="o.value">{{ o.label }}</el-checkbox>
            </el-checkbox-group>
          </el-form-item>
          <el-form-item label="C2. 单次训练您能投入的时长？（单选）" prop="questionnaire.c2Duration">
            <el-radio-group v-model="form.questionnaire.c2Duration">
              <el-radio v-for="o in opts.c2Duration" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="C3. 您希望多久见到一次效果反馈？（单选）" prop="questionnaire.c3Feedback">
            <el-radio-group v-model="form.questionnaire.c3Feedback">
              <el-radio v-for="o in opts.c3Feedback" :key="o.value" :value="o.value">{{ o.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
        </div>

        <!-- 模块 D 服务偏好 -->
        <div class="survey-section">
          <div class="survey-section-title">四、服务偏好</div>
          <el-form-item label="D1. 您最希望获得的支持？（单选）" prop="questionnaire.d1Support">
            <el-select v-model="form.questionnaire.d1Support" placeholder="请选择" style="width:100%">
              <el-option v-for="o in opts.d1Support" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="D2. 您倾向的服务形式？（单选）" prop="questionnaire.d2Service">
            <el-select v-model="form.questionnaire.d2Service" placeholder="请选择" style="width:100%">
              <el-option v-for="o in opts.d2Service" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item>
          <el-button type="primary" style="width: 100%" :loading="loading" @click="onSubmit">
            提交注册申请
          </el-button>
        </el-form-item>
      </el-form>

      <div class="foot">
        已有账号？<el-link type="primary" :underline="false" @click="router.push('/login')">返回登录</el-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Postcard, Iphone } from '@element-plus/icons-vue'
import { register } from '@/modules/auth/api'

const router = useRouter()

const formRef = ref()
const loading = ref(false)

// 数值题直接存数值，避免后端再做文字→数值转换
const opts = {
  a1Goal: [
    { value: 'fatloss', label: '减脂瘦身' }, { value: 'muscle', label: '增肌塑形' },
    { value: 'relax', label: '情绪调节/解压' }, { value: 'perform', label: '运动表现提升' },
    { value: 'rehab', label: '康复/改善疼痛' }
  ],
  a2Types: [
    { value: 'strength', label: '力量器械' }, { value: 'group', label: '团体课（瑜伽/普拉提/尊巴）' },
    { value: 'cardio', label: '有氧（跑步/单车/椭圆机）' }, { value: 'functional', label: '功能性/体态矫正' },
    { value: 'outdoor', label: '球类/户外' }
  ],
  a3Intensity: [
    { value: 0.3, label: '舒缓放松 → 0.3' }, { value: 0.6, label: '适度挑战 → 0.6' },
    { value: 1.0, label: '大汗淋漓/力竭 → 1.0' }
  ],
  a4Env: [
    { value: 'solo', label: '安静专注（一对一/自主）' }, { value: 'coach', label: '活跃互动（教练带练）' },
    { value: 'social', label: '社交氛围（团课/搭子）' }
  ],
  a5Parts: [
    { value: 'abdomen', label: '腹部核心' }, { value: 'glutes', label: '臀腿' },
    { value: 'shoulders', label: '肩背' }, { value: 'arms', label: '手臂' }, { value: 'full', label: '全身协调' }
  ],
  b1Job: [
    { value: 'desk', label: '久坐办公' }, { value: 'stand', label: '站立走动' },
    { value: 'labor', label: '体力劳动' }, { value: 'free', label: '学生/自由职业' }
  ],
  b2Frequency: [
    { value: 0.3, label: '1-2次 → 0.3' }, { value: 0.7, label: '3-4次 → 0.7' }, { value: 1.0, label: '5次以上 → 1.0' }
  ],
  b3Experience: [
    { value: 0.2, label: '完全新手 → 0.2' }, { value: 0.5, label: '半年以内 → 0.5' },
    { value: 0.8, label: '半年到2年 → 0.8' }, { value: 1.0, label: '2年以上 → 1.0' }
  ],
  b4Habits: [
    { value: 'lateNight', label: '经常熬夜（凌晨1点后）' }, { value: 'heavyDiet', label: '饮食偏重/常外卖' },
    { value: 'lessSleep', label: '睡眠不足6小时' }, { value: 'smokeDrink', label: '有吸烟/饮酒习惯' },
    { value: 'none', label: '以上都没有' }
  ],
  b5Limits: [
    { value: 'none', label: '无限制' }, { value: 'kneeAnkle', label: '膝盖/踝关节问题' },
    { value: 'lumbarCervical', label: '腰椎/颈椎问题' }, { value: 'shoulderWrist', label: '肩袖/手腕问题' },
    { value: 'cardio', label: '心血管/血压/血糖问题' }
  ],
  c1Slots: [
    { value: 'WD_0609', label: '工作日 6:00-9:00' }, { value: 'WD_1214', label: '工作日 12:00-14:00' },
    { value: 'WD_1820', label: '工作日 18:00-20:00' }, { value: 'WD_2022', label: '工作日 20:00-22:00' },
    { value: 'WE_0912', label: '周末上午 9:00-12:00' }, { value: 'WE_1418', label: '周末下午 14:00-18:00' },
    { value: 'WE_1821', label: '周末晚上 18:00-21:00' }
  ],
  c2Duration: [
    { value: '30-45', label: '30-45分钟' }, { value: '45-60', label: '45-60分钟' }, { value: '60-90', label: '60-90分钟' }
  ],
  c3Feedback: [
    { value: 'weekly', label: '每周' }, { value: 'biweekly', label: '每两周' }, { value: 'monthly', label: '每月' }
  ],
  d1Support: [
    { value: 'guidance', label: '专业动作指导' }, { value: 'diet', label: '饮食营养建议' },
    { value: 'companion', label: '监督陪伴打卡' }, { value: 'data', label: '数据变化反馈' }
  ],
  d2Service: [
    { value: 'private', label: '一对一私教' }, { value: 'smallGroup', label: '2-4人小团课' },
    { value: 'self', label: '自主训练+定期指导' }, { value: 'noNeed', label: '暂不需要' }
  ]
}

const emptyQuestionnaire = () => ({
  a1Goal: '', a2Types: [], a3Intensity: null, a4Env: '', a5Parts: [],
  b1Job: '', b2Frequency: null, b3Experience: null, b4Habits: [], b5Limits: [],
  c1Slots: [], c2Duration: '', c3Feedback: '', d1Support: '', d2Service: ''
})

const form = reactive({
  username: '', realName: '', phone: '', password: '', confirmPassword: '',
  questionnaire: emptyQuestionnaire()
})

// “以上都没有/无限制”与其他项互斥
function onExclusive(list, exclusive) {
  if (!Array.isArray(list)) return
  if (list.includes(exclusive) && list.length > 1) {
    const idx = list.indexOf(exclusive)
    list.splice(0, list.length, exclusive)
  }
}

const required = (msg) => [{ required: true, message: msg, trigger: 'change' }]
const rules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{4,20}$/, message: '账号须为 4-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/, message: '密码须为 8-32 位且同时包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  'questionnaire.a1Goal': required('请选择首要健身目标'),
  'questionnaire.a3Intensity': required('请选择训练强度'),
  'questionnaire.a4Env': required('请选择训练氛围'),
  'questionnaire.b1Job': required('请选择职业性质'),
  'questionnaire.b2Frequency': required('请选择每周训练次数'),
  'questionnaire.b3Experience': required('请选择健身经验'),
  'questionnaire.c1Slots': required('请选择可到店时段'),
  'questionnaire.c2Duration': required('请选择单次时长'),
  'questionnaire.c3Feedback': required('请选择反馈频率'),
  'questionnaire.d1Support': required('请选择期望支持'),
  'questionnaire.d2Service': required('请选择服务形式')
}

async function onSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.questionnaire.b4Habits.includes('none') && form.questionnaire.b4Habits.length > 1) {
    ElMessage.warning('B4「以上都没有」不能与其他习惯同时选择')
    return
  }
  if (form.questionnaire.b5Limits.includes('none') && form.questionnaire.b5Limits.length > 1) {
    ElMessage.warning('B5「无限制」不能与其他身体限制同时选择')
    return
  }
  loading.value = true
  try {
    await register({
      username: form.username,
      password: form.password,
      realName: form.realName,
      phone: form.phone || undefined,
      questionnaire: { ...form.questionnaire, a3Intensity: Number(form.questionnaire.a3Intensity),
        b2Frequency: Number(form.questionnaire.b2Frequency), b3Experience: Number(form.questionnaire.b3Experience) }
    })
    ElMessage.success('注册申请已提交，请等待管理员审核')
    router.push('/login')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-wrap {
  min-height: 100%; display: flex; align-items: flex-start; justify-content: center;
  background: linear-gradient(135deg, #1f2d3d 0%, #2b5876 55%, #4e8cff 100%);
  padding: 30px 0;
}
.register-card {
  width: 620px; background: #fff; border-radius: 12px; padding: 30px 34px 24px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.25);
}
.login-title { text-align: center; margin-bottom: 12px; }
.login-title h1 { font-size: 21px; margin: 0 0 8px; }
.survey-tip { margin-bottom: 12px; }
.survey-section { margin: 6px 0 4px; }
.survey-section-title {
  font-size: 15px; font-weight: 600; color: #2b5876; margin: 14px 0 8px;
  padding-left: 8px; border-left: 3px solid #4e8cff;
}
.foot { text-align: center; font-size: 13px; margin-top: 6px; }
:deep(.el-divider__text) { font-weight: 600; color: #2b5876; }
:deep(.el-checkbox), :deep(.el-radio) { margin-right: 18px; }
</style>
