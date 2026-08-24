<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>患者管理</h1>

      <!-- 搜索栏 -->
      <div class="search-bar">
        <input v-model="keyword" placeholder="搜索姓名或电话" class="input" />
        <button @click="search" class="btn">搜索</button>
        <button @click="loadPatients()" class="reset-btn">重置</button>
      </div>

      <!-- 新增患者表单 -->
      <div class="add-form">
        <input v-model="newName" placeholder="姓名" class="input" />
        <select v-model="newGender" class="input">
          <option value="1">男</option>
          <option value="0">女</option>
        </select>
        <input v-model="newAge" placeholder="年龄" class="input" />
        <input v-model="newPhone" placeholder="电话" class="input" />
        <input v-model="newAddress" placeholder="地址" class="input" />
        <button @click="addPatient" class="btn">新增患者</button>
      </div>

      <!-- 患者表格 -->
      <table class="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>姓名</th>
            <th>性别</th>
            <th>年龄</th>
            <th>电话</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="p in patients" :key="p.id">
            <td>{{ p.id }}</td>
            <td>{{ p.name }}</td>
            <td>{{ p.gender === 1 ? '男' : '女' }}</td>
            <td>{{ p.age }}</td>
            <td>{{ p.phone }}</td>
            <td>
              <button @click="viewHistory(p)" class="history-btn">病历</button>
              <button @click="deletePatient(p.id)" class="del-btn">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 历史病历弹窗 -->
    <div v-if="showHistory" class="dialog-mask" @click.self="showHistory = false">
      <div class="dialog">
        <h3>「{{ currentPatient.name }}」的诊断记录</h3>
        <div v-if="historyList.length === 0" class="empty">暂无诊断记录</div>
        <div v-for="(h, i) in historyList" :key="h.id" class="history-item">
          <div class="history-time">第 {{ historyList.length - i }} 次（{{ formatTime(h.createdAt) }}）</div>
          <div class="history-diagnosis">诊断：{{ h.diagnosis || '无' }}</div>
          <div class="history-treatment">处理：{{ h.treatment || '无' }}</div>
        </div>
        <div class="dialog-btns">
          <button @click="showHistory = false" class="cancel-btn">关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, onMounted } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";

  const patients = ref([])
  const keyword = ref('')
  const newName = ref('')
  const newGender = ref('1')
  const newAge = ref('')
  const newPhone = ref('')
  const newAddress = ref('')
  const router = useRouter()

  // 历史病历弹窗相关
  const showHistory = ref(false)
  const historyList = ref([])
  const currentPatient = ref({})

  // 加载患者列表（可选关键字）
  async function loadPatients(kw = '') {
    const result = await request.get('/patients', {
      params: { keyword: kw, page: 1, size: 100 }
    })
    if (result.code === 200) {
      patients.value = result.data.records
    }
  }

  // 搜索
  function search() {
    loadPatients(keyword.value)
  }

  // 新增患者
  async function addPatient() {
    const result = await request.post('/patients', {
      name: newName.value,
      gender: Number(newGender.value),
      age: Number(newAge.value),
      phone: newPhone.value,
      address: newAddress.value
    })
    if (result.code === 200) {
      alert('新增成功')
      newName.value = ''
      newAge.value = ''
      newPhone.value = ''
      newAddress.value = ''
      loadPatients()
    }
  }

  // 查看历史病历
  async function viewHistory(patient) {
    currentPatient.value = patient
    const result = await request.get('/dossiers/patient/' + patient.id)
    if (result.code === 200) {
      historyList.value = result.data
      showHistory.value = true
    }
  }

  // 格式化时间（去掉 T 和秒）
  function formatTime(t) {
    if (!t) return ''
    return t.replace('T', ' ').substring(0, 16)
  }

  // 删除患者
  async function deletePatient(id) {
    if (confirm('确定删除该患者吗？')) {
      const result = await request.delete('/patients/' + id)
      if (result.code === 200) {
        alert('删除成功')
        loadPatients()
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

  onMounted(() => loadPatients())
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
  max-width: 1000px;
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

.search-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
}

.add-form {
  display: flex;
  gap: 10px;
  margin-bottom: 25px;
}

.input {
  height: 40px;
  padding: 0 12px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  font-size: 14px;
  outline: none;
  flex: 1;
  box-sizing: border-box;
}
.input:focus {
  border-color: #409EFF;
}

.btn {
  height: 40px;
  padding: 0 18px;
  border: none;
  border-radius: 4px;
  background: #409EFF;
  color: #fff;
  font-size: 14px;
  cursor: pointer;
  white-space: nowrap;
}
.btn:hover {
  background: #66b1ff;
}

.reset-btn {
  height: 40px;
  padding: 0 18px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  color: #606266;
  cursor: pointer;
  white-space: nowrap;
}

.history-btn {
  border: 1px solid #409EFF;
  background: #fff;
  color: #409EFF;
  border-radius: 4px;
  padding: 4px 12px;
  cursor: pointer;
  margin-right: 8px;
}
.history-btn:hover {
  background: #ecf5ff;
}

.del-btn {
  border: 1px solid #f56c6c;
  background: #fff;
  color: #f56c6c;
  border-radius: 4px;
  padding: 4px 12px;
  cursor: pointer;
}
.del-btn:hover {
  background: #fef0f0;
}

.table {
  width: 100%;
  border-collapse: collapse;
}

.table th,
.table td {
  padding: 12px 15px;
  text-align: left;
  border-bottom: 1px solid #ebeef5;
}

.table thead th {
  background: #f5f7fa;
  color: #606266;
  font-weight: 600;
}

.table tbody tr:hover {
  background: #ecf5ff;
}

/* 弹窗 */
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
  width: 500px;
  max-height: 70vh;
  overflow-y: auto;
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
.empty {
  text-align: center;
  color: #909399;
  padding: 20px 0;
}
.history-item {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px 14px;
}
.history-time {
  font-size: 13px;
  color: #409EFF;
  margin-bottom: 8px;
  font-weight: 600;
}
.history-diagnosis {
  font-size: 14px;
  color: #303133;
  margin-bottom: 4px;
}
.history-treatment {
  font-size: 14px;
  color: #606266;
}
.dialog-btns {
  display: flex;
  justify-content: flex-end;
}
.cancel-btn {
  height: 38px;
  padding: 0 20px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  color: #606266;
  cursor: pointer;
}
</style>
