<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>收费管理</h1>

      <!-- 收费表单 -->
      <div class="form">
        <input v-model="prescriptionId" placeholder="处方ID" class="input" />
        <input v-model="amount" placeholder="金额" class="input" />
        <select v-model="payMethod" class="input">
          <option value="CASH">现金</option>
          <option value="WECHAT">微信</option>
          <option value="ALIPAY">支付宝</option>
        </select>
        <button @click="pay" class="btn">收费</button>
      </div>

      <!-- 收费记录列表 -->
      <table class="table">
        <thead>
          <tr>
            <th>处方ID</th>
            <th>金额</th>
            <th>支付方式</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in records" :key="r.id">
            <td>{{ r.prescriptionId }}</td>
            <td>{{ r.amount }}</td>
            <td>{{ payMethodName(r.payMethod) }}</td>
            <td>{{ r.status === 'PAID' ? '已支付' : '已退费' }}</td>
            <td>
              <button v-if="r.status === 'PAID'" @click="refund(r.id)" class="refund-btn">退费</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
  import { ref, onMounted } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";

  const router = useRouter()
  const prescriptionId = ref('')
  const amount = ref('')
  const payMethod = ref('CASH')
  const records = ref([])

  // 支付方式转中文
  function payMethodName(m) {
    const map = { CASH: '现金', WECHAT: '微信', ALIPAY: '支付宝' }
    return map[m] || m
  }

  // 加载收费记录
  async function loadRecords() {
    const result = await request.get('/pay')
    if (result.code === 200) {
      records.value = result.data
    }
  }

  // 收费
  async function pay() {
    const result = await request.post('/pay', {
      prescriptionId: Number(prescriptionId.value),
      amount: Number(amount.value),
      payMethod: payMethod.value
    })
    if (result.code === 200) {
      alert('收费成功')
      loadRecords()
    }
  }

  // 退费
  async function refund(id) {
    const result = await request.put(`/pay/${id}/refund`)
    if (result.code === 200) {
      alert('退费成功')
      loadRecords()
    }
  }

  async function logout() {
    await request.post('/auth/logout')
    localStorage.removeItem('accessToken')
    localStorage.removeItem('role')
    localStorage.removeItem('name')
    router.push('/login')
  }

  onMounted(loadRecords)
</script>

<style scoped>
.page { min-height: 100vh; background: #f0f2f5; }
.header { height: 60px; display: flex; justify-content: space-between; align-items: center; padding: 0 30px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.title { font-size: 18px; font-weight: 600; color: #303133; }
.logout-btn { border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; padding: 8px 16px; cursor: pointer; }
.logout-btn:hover { color: #409EFF; border-color: #409EFF; }
.content { max-width: 800px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
.form { display: flex; gap: 10px; margin-bottom: 25px; }
.input { height: 40px; padding: 0 12px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; flex: 1; }
.input:focus { border-color: #409EFF; }
.btn { height: 40px; padding: 0 20px; border: none; border-radius: 4px; background: #409EFF; color: #fff; font-size: 14px; cursor: pointer; white-space: nowrap; }
.btn:hover { background: #66b1ff; }
.table { width: 100%; border-collapse: collapse; }
.table th, .table td { padding: 12px 15px; text-align: left; border-bottom: 1px solid #ebeef5; }
.table thead th { background: #f5f7fa; color: #606266; font-weight: 600; }
.table tbody tr:hover { background: #ecf5ff; }
.refund-btn { border: 1px solid #f56c6c; background: #fff; color: #f56c6c; border-radius: 4px; padding: 4px 12px; cursor: pointer; }
.refund-btn:hover { background: #fef0f0; }
</style>
