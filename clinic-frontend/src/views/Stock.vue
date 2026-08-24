<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>库存管理</h1>
      <!-- 入库表单 -->
      <div class="form">
        <input v-model="drugName" placeholder="药品名称" class="input" @blur="searchDrug" />
        <input v-model="batchNo" placeholder="批号" class="input" />
        <input v-model="quantity" placeholder="数量" class="input" />
        <input v-model="expireDate" placeholder="有效期(2026-09-01)" class="input" />
        <button @click="stockIn" class="btn">入库</button>
      </div>

      <!-- 查到的药品信息 -->
      <div v-if="foundDrug" class="drug-info">
        💊 {{ foundDrug.name }}　规格：{{ foundDrug.specification }}　单位：{{ foundDrug.unit }}
      </div>

      <!-- 药品不存在提示 -->
      <div v-if="drugNotFound" class="no-drug">
        ❌ 药品不存在
        <button @click="openCreateDialog" class="btn">新增药品</button>
      </div>

      <!-- 过期预警 -->
      <div class="expiring-bar">
        <h3>30 天内到期批次</h3>
        <button @click="loadExpiring" class="refresh-btn">刷新预警</button>
      </div>
      <table class="table">
        <thead>
          <tr>
            <th>药品ID</th>
            <th>批号</th>
            <th>数量</th>
            <th>有效期</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="b in expiring" :key="b.id">
            <td>{{ b.drugId }}</td>
            <td>{{ b.batchNo }}</td>
            <td>{{ b.quantity }}</td>
            <td>{{ b.expireDate }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新增药品弹窗 -->
    <div v-if="showCreateDialog" class="dialog-mask">
      <div class="dialog">
        <h3>新增药品</h3>
        <input v-model="newDrug.name" placeholder="药品名称" class="input" />
        <input v-model="newDrug.specification" placeholder="规格(0.5g×24粒)" class="input" />
        <input v-model="newDrug.unit" placeholder="单位(盒)" class="input" />
        <input v-model="newDrug.manufacturer" placeholder="生产厂家" class="input" />
        <div class="dialog-btns">
          <button @click="createDrug" class="btn">确定新增</button>
          <button @click="showCreateDialog = false" class="cancel-btn">取消</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, onMounted } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";

  const router = useRouter()
  const drugName = ref('')
  const drugId = ref('')
  const foundDrug = ref(null)
  const drugNotFound = ref(false)       // 药品不存在状态
  const showCreateDialog = ref(false)   // 新增弹窗开关
  const newDrug = ref({ name: '', specification: '', unit: '', manufacturer: '' })
  const batchNo = ref('')
  const quantity = ref('')
  const expireDate = ref('')
  const expiring = ref([])

  // 药品名失焦时查药品，自动带出 ID
  async function searchDrug() {
    if (!drugName.value) return
    const result = await request.get('/drugs', { params: { keyword: drugName.value } })
    if (result.code === 200) {
      const matched = result.data.find(x => x.name === drugName.value)
      if (matched) {
        drugId.value = matched.id
        foundDrug.value = matched
        drugNotFound.value = false
      } else {
        drugId.value = ''
        foundDrug.value = null
        drugNotFound.value = true   // 显示"药品不存在 + 新增按钮"
      }
    }
  }

  // 打开新增弹窗（预填名称）
  function openCreateDialog() {
    newDrug.value.name = drugName.value
    showCreateDialog.value = true
  }

  // 新增药品
  async function createDrug() {
    const result = await request.post('/drugs', {
      name: newDrug.value.name,
      specification: newDrug.value.specification,
      unit: newDrug.value.unit,
      manufacturer: newDrug.value.manufacturer
    })
    if (result.code === 200) {
      showCreateDialog.value = false
      drugNotFound.value = false
      drugName.value = newDrug.value.name
      await searchDrug()   // 重新查，选中新药品
    }
  }

  // 入库
  async function stockIn() {
    if (!drugId.value) {
      alert('请先输入药品名称并确认')
      return
    }
    const result = await request.post('/stock/in', {
      drugId: Number(drugId.value),
      batchNo: batchNo.value,
      quantity: Number(quantity.value),
      expireDate: expireDate.value
    })
    if (result.code === 200) {
      alert('入库成功')
      batchNo.value = ''
      quantity.value = ''
      expireDate.value = ''
      loadExpiring()
    }
  }

  // 查 30 天内到期批次
  async function loadExpiring() {
    const result = await request.get('/stock/expiring', { params: { days: 30 } })
    if (result.code === 200) {
      expiring.value = result.data
    }
  }

  async function logout() {
    await request.post('/auth/logout')
    localStorage.removeItem('accessToken')
    localStorage.removeItem('role')
    localStorage.removeItem('name')
    router.push('/login')
  }

  onMounted(loadExpiring)
</script>

<style scoped>
.page { min-height: 100vh; background: #f0f2f5; }
.header { height: 60px; display: flex; justify-content: space-between; align-items: center; padding: 0 30px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.title { font-size: 18px; font-weight: 600; color: #303133; }
.logout-btn { border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; padding: 8px 16px; cursor: pointer; }
.logout-btn:hover { color: #409EFF; border-color: #409EFF; }
.content { max-width: 1300px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
.form { display: flex; gap: 10px; margin-bottom: 15px; }
.drug-info { background: #ecf5ff; color: #409EFF; padding: 10px 14px; border-radius: 4px; font-size: 14px; margin-bottom: 20px; }
.no-drug { background: #fef0f0; color: #f56c6c; padding: 12px 14px; border-radius: 4px; margin-bottom: 20px; display: flex; align-items: center; gap: 15px; }
.no-drug .btn { height: 36px; font-size: 14px; }
.input { height: 40px; padding: 0 12px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; flex: 1; box-sizing: border-box; }
.input:focus { border-color: #409EFF; }
.btn { height: 40px; padding: 0 20px; border: none; border-radius: 4px; background: #409EFF; color: #fff; font-size: 14px; cursor: pointer; white-space: nowrap; }
.btn:hover { background: #66b1ff; }
.expiring-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 15px; }
h3 { font-size: 15px; color: #606266; margin: 0; }
.refresh-btn { border: 1px solid #dcdfe6; background: #fff; color: #606266; border-radius: 4px; padding: 6px 14px; cursor: pointer; }
.refresh-btn:hover { color: #409EFF; border-color: #409EFF; }
.table { width: 100%; border-collapse: collapse; }
.table th, .table td { padding: 12px 15px; text-align: left; border-bottom: 1px solid #ebeef5; }
.table thead th { background: #f5f7fa; color: #606266; font-weight: 600; }
.table tbody tr:hover { background: #ecf5ff; }
.dialog-mask { position: fixed; top: 0; left: 0; width: 100%; height: 100%; background: rgba(0,0,0,0.4); display: flex; justify-content: center; align-items: center; z-index: 100; }
.dialog { width: 380px; background: #fff; border-radius: 8px; padding: 25px; display: flex; flex-direction: column; gap: 12px; }
.dialog h3 { margin: 0; font-size: 18px; color: #303133; }
.dialog-btns { display: flex; gap: 10px; }
.dialog-btns .btn { flex: 1; }
.cancel-btn { flex: 1; height: 40px; border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; cursor: pointer; }
</style>
