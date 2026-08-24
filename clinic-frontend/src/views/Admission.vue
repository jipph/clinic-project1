<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>接诊挂号</h1>

      <!-- 第一步：查患者 -->
      <div class="form">
        <input v-model="name" placeholder="患者姓名" class="input" />
        <input v-model="phone" placeholder="患者电话" class="input" />
      </div>

      <!-- 查询结果：找到患者 -->
      <div v-if="patient" class="patient-info">
        👤 患者ID：{{ patient.id }}　姓名：{{ patient.name }}
        <div class="last-visit">上次诊断时间：{{ lastVisitTime }}</div>
        <div class="last-visit">上次主诉：{{ lastComplaint }}</div>
      </div>

      <!-- 查询结果：无该用户 -->
      <div v-if="noUser" class="no-user">
        ❌ 无该用户
        <button @click="openCreateDialog" class="btn">创建新用户</button>
      </div>

      <!-- 第二步：主诉 + 创建接诊 -->
      <div v-if="patient" class="form">
        <input v-model="complaint" placeholder="主诉（如：头痛发热三天）" class="input" />
        <button @click="createAdmission" class="btn">创建接诊</button>
      </div>
    </div>

    <!-- 新建患者弹窗 -->
    <div v-if="showCreateDialog" class="dialog-mask">
      <div class="dialog">
        <h3>创建新用户</h3>
        <input v-model="newPatient.name" placeholder="姓名" class="input" />
        <input v-model="newPatient.phone" placeholder="电话" class="input" />
        <input v-model="newPatient.gender" placeholder="性别(1男 0女)" class="input" />
        <input v-model="newPatient.age" placeholder="年龄" class="input" />
        <input v-model="newPatient.address" placeholder="地址" class="input" />
        <div class="dialog-btns">
          <button @click="createPatient" class="btn">确定创建</button>
          <button @click="showCreateDialog = false" class="cancel-btn">取消</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, watch } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";
  import { debounce } from "../utils/debounce.js";

  const router = useRouter()
  const name = ref('')
  const phone = ref('')
  const patient = ref(null)        // 查到的患者
  const lastVisitTime = ref('')    // 上次诊断时间
  const lastComplaint = ref('')    // 上次诊断主诉
  const noUser = ref(false)        // 是否"无该用户"
  const complaint = ref('')
  const showCreateDialog = ref(false)   // 弹窗开关

  // 新建患者表单（弹窗里的）
  const newPatient = ref({ name: '', phone: '', gender: '', age: '', address: '' })

  // 查询患者
  async function searchPatient() {
    if (!name.value || !phone.value) return
    const result = await request.get('/patients/check', {
      params: { name: name.value, phone: phone.value }
    })
    if (result.data) {
      // 找到患者
      patient.value = result.data
      noUser.value = false
      // 查最近一次接诊时间
      const admissionResult = await request.get('/admissions', {
        params: { patientId: result.data.id }
      })
      if (admissionResult.data && admissionResult.data.length > 0) {
        lastVisitTime.value = admissionResult.data[0].visitTime
        lastComplaint.value = admissionResult.data[0].chiefComplaint
      } else {
        lastVisitTime.value = '无就诊记录'
        lastComplaint.value = '无'
      }
    } else {
      // 无该用户
      patient.value = null
      noUser.value = true
    }
  }

  // 防抖查询：500ms 内没再输入才真正查
  const debouncedSearch = debounce(searchPatient, 500)

  // 监听姓名和电话：两个都非空时，防抖查询
  watch([name, phone], () => {
    if (name.value && phone.value) {
      debouncedSearch()
    }
  })

  // 打开新建弹窗（预填姓名电话）
  function openCreateDialog() {
    newPatient.value.name = name.value
    newPatient.value.phone = phone.value
    showCreateDialog.value = true
  }

  // 创建新用户
  async function createPatient() {
    const result = await request.post('/patients', {
      name: newPatient.value.name,
      phone: newPatient.value.phone,
      gender: Number(newPatient.value.gender),
      age: Number(newPatient.value.age),
      address: newPatient.value.address
    })
    if (result.code === 200) {
      showCreateDialog.value = false
      noUser.value = false
      // 重新查询，选中新建的患者
      await searchPatient()
    }
  }

  // 创建接诊
  async function createAdmission() {
    const result = await request.post('/admissions', {
      patientId: patient.value.id,
      chiefComplaint: complaint.value
    })
    if (result.code === 200) {
      if (confirm('接诊创建成功！是否去书写病历？')) {
        router.push({ path: '/dossier', query: { name: name.value, phone: phone.value } })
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
.page {
  min-height: 100vh;
  background: #f0f2f5;
}
.header {
  height: 60px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 30px;
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}
.title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}
.logout-btn {
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  color: #606266;
  padding: 8px 16px;
  cursor: pointer;
}
.logout-btn:hover {
  color: #409EFF;
  border-color: #409EFF;
}
.content {
  max-width: 600px;
  margin: 30px auto;
  padding: 30px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}
h1 {
  font-size: 20px;
  color: #303133;
  margin: 0 0 20px;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-bottom: 15px;
}
.input {
  height: 42px;
  padding: 0 14px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  font-size: 14px;
  outline: none;
  width: 100%;
  box-sizing: border-box;
}
.input:focus {
  border-color: #409EFF;
}
.btn {
  height: 42px;
  border: none;
  border-radius: 4px;
  background: #409EFF;
  color: #fff;
  font-size: 15px;
  cursor: pointer;
}
.btn:hover {
  background: #66b1ff;
}
.patient-info {
  background: #ecf5ff;
  color: #409EFF;
  padding: 12px 14px;
  border-radius: 4px;
  font-size: 14px;
  margin: 15px 0;
}
.last-visit {
  margin-top: 6px;
  color: #606266;
  font-size: 13px;
}
.no-user {
  background: #fef0f0;
  color: #f56c6c;
  padding: 12px 14px;
  border-radius: 4px;
  margin: 15px 0;
  display: flex;
  align-items: center;
  gap: 15px;
}
.no-user .btn {
  height: 36px;
  font-size: 14px;
}
.dialog-mask {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 100;
}
.dialog {
  width: 380px;
  background: #fff;
  border-radius: 8px;
  padding: 25px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.dialog h3 {
  margin: 0;
  font-size: 18px;
  color: #303133;
}
.dialog-btns {
  display: flex;
  gap: 10px;
}
.dialog-btns .btn {
  flex: 1;
}
.cancel-btn {
  flex: 1;
  height: 42px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  color: #606266;
  cursor: pointer;
}
</style>
