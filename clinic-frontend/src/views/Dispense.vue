<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>发药确认</h1>

      <table class="table">
        <thead>
          <tr>
            <th>处方ID</th>
            <th>医生</th>
            <th>患者</th>
            <th>药品明细</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="p in pending" :key="p.prescriptionId">
            <td>{{ p.prescriptionId }}</td>
            <td>{{ p.doctorName }}</td>
            <td>{{ p.patientName }}</td>
            <td>
              <div v-for="(drug, i) in p.drugs" :key="i" class="drug-line">
                💊 {{ drug.drugName }} {{ drug.frequency }} × {{ drug.days }}天
              </div>
            </td>
            <td>
              <button @click="dispense(p.prescriptionId)" class="dispense-btn">确认发药</button>
            </td>
          </tr>
        </tbody>
      </table>

      <p v-if="pending.length === 0" class="empty">暂无待发药处方</p>
    </div>
  </div>
</template>

<script setup>
  import { ref, onMounted } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";

  const router = useRouter()
  const pending = ref([])

  // 加载待发药队列（含医生、患者、药品明细）
  async function loadPending() {
    const result = await request.get('/dispense/pending')
    if (result.code === 200) {
      pending.value = result.data
    }
  }

  // 确认发药
  async function dispense(id) {
    if (confirm('确认发药？发药后将扣减库存')) {
      const result = await request.post(`/dispense/${id}`)
      if (result.code === 200) {
        alert('发药成功')
        loadPending()   // 发药后刷新队列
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

  onMounted(loadPending)
</script>

<style scoped>
.page { min-height: 100vh; background: #f0f2f5; }
.header { height: 60px; display: flex; justify-content: space-between; align-items: center; padding: 0 30px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.title { font-size: 18px; font-weight: 600; color: #303133; }
.logout-btn { border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; padding: 8px 16px; cursor: pointer; }
.logout-btn:hover { color: #409EFF; border-color: #409EFF; }
.content { max-width: 1000px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
.table { width: 100%; border-collapse: collapse; }
.table th, .table td { padding: 12px 15px; text-align: left; border-bottom: 1px solid #ebeef5; vertical-align: top; }
.table thead th { background: #f5f7fa; color: #606266; font-weight: 600; }
.table tbody tr:hover { background: #ecf5ff; }
.drug-line { padding: 3px 0; font-size: 13px; color: #606266; }
.dispense-btn { border: 1px solid #67c23a; background: #fff; color: #67c23a; border-radius: 4px; padding: 4px 12px; cursor: pointer; }
.dispense-btn:hover { background: #f0f9eb; }
.empty { text-align: center; color: #909399; padding: 30px 0; }
</style>
