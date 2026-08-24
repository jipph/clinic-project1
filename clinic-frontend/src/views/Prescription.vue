<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>开具处方</h1>

      <!-- 第一步：查患者 -->
      <div class="form">
        <input v-model="name" placeholder="患者姓名" class="input" />
        <input v-model="phone" placeholder="患者电话" class="input" />
      </div>

      <!-- 患者 + 接诊 + 病历信息 -->
      <div v-if="patient" class="patient-info">
        👤 患者ID：{{ patient.id }}　姓名：{{ patient.name }}
        <div class="detail">接诊ID：{{ admissionId }}（自动关联）</div>
        <div class="detail">病历ID：{{ dossierId }}（自动关联）</div>
      </div>

      <!-- 无病历提示 -->
      <div v-if="patient && !hasDossier" class="no-user">
        ❌ 该患者还没有病历，请先书写病历
      </div>

      <!-- 第二步：药品明细（有病历才显示） -->
      <div v-if="patient && hasDossier" class="form">
        <h3>药品明细</h3>
        <div v-for="(d, index) in drugs" :key="index" class="drug-item">
          <div class="drug-row">
            <input v-model="d.drugName" placeholder="药品名" class="input" @blur="searchDrug(d)" />
            <input v-model="d.dosage" placeholder="剂量(0.5)" class="input" />
            <input v-model="d.frequency" placeholder="频次(tid)" class="input" />
            <input v-model="d.days" placeholder="天数" class="input" />
            <button @click="removeDrug(index)" class="del-btn">删除</button>
          </div>
          <!-- 药品详情（查到后显示） -->
          <div v-if="d.drug" class="drug-detail">
            💊 {{ d.drug.name }}　规格：{{ d.drug.specification }}　单位：{{ d.drug.unit }}　厂家：{{ d.drug.manufacturer }}
          </div>
        </div>

        <button @click="addDrug" class="add-btn">+ 添加药品</button>
        <button @click="createPrescription" class="btn">保存处方</button>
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
  const admissionId = ref('')
  const dossierId = ref('')
  const hasDossier = ref(false)

  // 药品列表：drugName 输入名称，drug 存查到的完整药品对象
  const drugs = ref([
    { drugName: '', drugId: '', drug: null, dosage: '', frequency: '', days: '' }
  ])

  // 查患者 + 关联接诊 + 病历
  async function searchPatient() {
    if (!name.value || !phone.value) return
    const result = await request.get('/patients/check', {
      params: { name: name.value, phone: phone.value }
    })
    if (result.data) {
      patient.value = result.data
      const admissionResult = await request.get('/admissions', {
        params: { patientId: result.data.id }
      })
      if (admissionResult.data && admissionResult.data.length > 0) {
        admissionId.value = admissionResult.data[0].id
        const dossierResult = await request.get('/dossiers', {
          params: { admissionId: admissionResult.data[0].id }
        })
        if (dossierResult.data) {
          dossierId.value = dossierResult.data.id
          hasDossier.value = true
        } else {
          hasDossier.value = false
        }
      } else {
        hasDossier.value = false
      }
    } else {
      patient.value = null
      hasDossier.value = false
      alert('该患者不存在')
    }
  }

  // 监听姓名电话，自动查询
  // 防抖查询：500ms 内没再输入才真正查
  const debouncedSearch = debounce(searchPatient, 500)

  watch([name, phone], () => {
    if (name.value && phone.value) {
      debouncedSearch()
    }
  })

  // 从病历页跳转过来时，自动填充并查询
  onMounted(() => {
    const route = router.currentRoute.value
    if (route.query.name && route.query.phone) {
      name.value = route.query.name
      phone.value = route.query.phone
      searchPatient()
    }
  })

  // 药品名失焦时查药品，存完整对象用于展示详情
  async function searchDrug(d) {
    if (!d.drugName) return
    const result = await request.get('/drugs')
    if (result.code === 200) {
      const matched = result.data.find(x => x.name === d.drugName)
      if (matched) {
        d.drugId = matched.id
        d.drug = matched   // 存完整药品对象
      } else {
        d.drugId = ''
        d.drug = null
        alert('药品不存在：' + d.drugName)
      }
    }
  }

  function addDrug() {
    drugs.value.push({ drugName: '', drugId: '', drug: null, dosage: '', frequency: '', days: '' })
  }

  function removeDrug(index) {
    drugs.value.splice(index, 1)
  }

  async function createPrescription() {
    // 校验：每个药品都必须查到（drugId 非空）
    for (const d of drugs.value) {
      if (!d.drugId) {
        alert('药品「' + d.drugName + '」不存在或未查询，请检查')
        return
      }
    }
    const result = await request.post('/prescriptions', {
      admissionId: Number(admissionId.value),
      dossierId: Number(dossierId.value),
      drugs: drugs.value.map(d => ({
        drugId: d.drugId,
        dosage: Number(d.dosage),
        frequency: d.frequency,
        days: Number(d.days)
      }))
    })
    if (result.code === 200) {
      alert('处方保存成功')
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
.content { max-width: 900px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
h3 { font-size: 15px; color: #606266; margin: 10px 0; }
.form { display: flex; flex-direction: column; gap: 14px; margin-bottom: 15px; }
.drug-item { display: flex; flex-direction: column; gap: 6px; }
.drug-row { display: flex; gap: 8px; align-items: center; }
.input { height: 40px; padding: 0 12px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; flex: 1; }
.input:focus { border-color: #409EFF; }
.drug-detail { background: #f5f7fa; color: #606266; padding: 8px 12px; border-radius: 4px; font-size: 13px; }
.del-btn { border: 1px solid #f56c6c; background: #fff; color: #f56c6c; border-radius: 4px; padding: 0 14px; cursor: pointer; }
.add-btn { height: 40px; border: 1px dashed #409EFF; background: #fff; color: #409EFF; border-radius: 4px; cursor: pointer; }
.btn { height: 42px; border: none; border-radius: 4px; background: #409EFF; color: #fff; font-size: 15px; cursor: pointer; }
.btn:hover { background: #66b1ff; }
.patient-info { background: #ecf5ff; color: #409EFF; padding: 12px 14px; border-radius: 4px; font-size: 14px; margin: 15px 0; }
.detail { margin-top: 6px; color: #606266; font-size: 13px; }
.no-user { background: #fef0f0; color: #f56c6c; padding: 12px 14px; border-radius: 4px; margin: 15px 0; font-size: 14px; }
</style>
