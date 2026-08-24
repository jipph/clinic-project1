<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>书写病历</h1>

      <!-- 第一步：查患者 -->
      <div class="form">
        <input v-model="name" placeholder="患者姓名" class="input" />
        <input v-model="phone" placeholder="患者电话" class="input" />
      </div>

      <!-- 查到患者 + 最近接诊信息 -->
      <div v-if="patient" class="patient-info">
        👤 患者ID：{{ patient.id }}　姓名：{{ patient.name }}
        <div class="detail">接诊ID：{{ admissionId }}（自动关联最近一次接诊）</div>
        <div class="detail">上次主诉：{{ lastComplaint }}</div>
      </div>

      <!-- 无接诊记录提示 -->
      <div v-if="patient && !hasAdmission" class="no-user">
        ❌ 该患者暂无接诊记录，请先完成接诊挂号
      </div>

      <!-- 第二步：写病历（有接诊才显示） -->
      <div v-if="patient && hasAdmission" class="form">
        <textarea v-model="diagnosis" placeholder="诊断结果（如：上呼吸道感染）" class="textarea"></textarea>
        <textarea v-model="treatment" placeholder="处理意见（如：口服抗生素，多休息）" class="textarea"></textarea>
        <button @click="createDossier" class="btn">保存病历</button>
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, watch, onMounted } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";
  import { debounce } from "../utils/debounce.js";

  const router = useRouter()
  const name = ref('')
  const phone = ref('')
  const patient = ref(null)
  const admissionId = ref('')       // 最近接诊 ID（自动带）
  const lastComplaint = ref('')     // 上次主诉
  const hasAdmission = ref(false)   // 是否有接诊记录
  const diagnosis = ref('')
  const treatment = ref('')

  // 查患者 + 自动关联最近接诊
  async function searchPatient() {
    if (!name.value || !phone.value) return
    const result = await request.get('/patients/check', {
      params: { name: name.value, phone: phone.value }
    })
    if (result.data) {
      patient.value = result.data
      // 查最近一次接诊
      const admissionResult = await request.get('/admissions', {
        params: { patientId: result.data.id }
      })
      if (admissionResult.data && admissionResult.data.length > 0) {
        admissionId.value = admissionResult.data[0].id          // 自动带接诊 ID
        lastComplaint.value = admissionResult.data[0].chiefComplaint
        hasAdmission.value = true
      } else {
        admissionId.value = ''
        lastComplaint.value = '无'
        hasAdmission.value = false
      }
    } else {
      patient.value = null
      hasAdmission.value = false
      alert('该患者不存在，请先创建患者')
    }
  }

  // 防抖查询：500ms 内没再输入才真正查
  const debouncedSearch = debounce(searchPatient, 500)

  // 监听姓名电话，防抖查询
  watch([name, phone], () => {
    if (name.value && phone.value) {
      debouncedSearch()
    }
  })

  // 从接诊页跳转过来时，自动填充并查询
  onMounted(() => {
    const route = router.currentRoute.value
    if (route.query.name && route.query.phone) {
      name.value = route.query.name
      phone.value = route.query.phone
      searchPatient()
    }
  })

  // 保存病历（ID 自动填）
  async function createDossier() {
    const result = await request.post('/dossiers', {
      admissionId: Number(admissionId.value),
      patientId: patient.value.id,
      diagnosis: diagnosis.value,
      treatment: treatment.value
    })
    if (result.code === 200) {
      if (confirm('病历保存成功！是否去开具处方？')) {
        router.push({ path: '/prescription', query: { name: name.value, phone: phone.value } })
      } else {
        diagnosis.value = ''
        treatment.value = ''
      }
    }
  }

  async function logout() {
    await request.post('/auth/logout')
    localStorage.removeItem('accessToken')
    localStorage.removeItem('role')
    localStorage.removeItem('name')
    router.push('/login')
  }
</script>

<style scoped>
.page { min-height: 100vh; background: #f0f2f5; }
.header { height: 60px; display: flex; justify-content: space-between; align-items: center; padding: 0 30px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.title { font-size: 18px; font-weight: 600; color: #303133; }
.logout-btn { border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; padding: 8px 16px; cursor: pointer; }
.logout-btn:hover { color: #409EFF; border-color: #409EFF; }
.content { max-width: 600px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
.form { display: flex; flex-direction: column; gap: 14px; margin-bottom: 15px; }
.input { height: 42px; padding: 0 14px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; width: 100%; box-sizing: border-box; }
.input:focus { border-color: #409EFF; }
.textarea { min-height: 100px; padding: 10px 14px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; resize: vertical; font-family: inherit; width: 100%; box-sizing: border-box; }
.textarea:focus { border-color: #409EFF; }
.btn { height: 42px; border: none; border-radius: 4px; background: #409EFF; color: #fff; font-size: 15px; cursor: pointer; }
.btn:hover { background: #66b1ff; }
.patient-info { background: #ecf5ff; color: #409EFF; padding: 12px 14px; border-radius: 4px; font-size: 14px; margin: 15px 0; }
.detail { margin-top: 6px; color: #606266; font-size: 13px; }
.no-user { background: #fef0f0; color: #f56c6c; padding: 12px 14px; border-radius: 4px; margin: 15px 0; font-size: 14px; }
</style>
