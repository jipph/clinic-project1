<template>
  <div class="page">
    <header class="header">
      <span class="title" @click="router.push('/home')" style="cursor: pointer;">🏥 诊所管理系统</span>
      <button @click="logout" class="logout-btn">退出登录</button>
    </header>

    <div class="content">
      <h1>药品目录</h1>
      <div class="search-bar">
        <input v-model="keyword" placeholder="搜索名称" class="input"/>
        <button @click="search" class="btn">搜索</button>
        <button @click="reset" class="reset-btn">重置</button>
      </div>
      <div class="form">
        <input v-model="name" placeholder="药品名称" class="input" />
        <input v-model="specification" placeholder="规格(0.5g×24粒)" class="input" />
        <input v-model="unit" placeholder="单位(盒)" class="input" />
        <input v-model="manufacturer" placeholder="生产厂家" class="input" />
        <button @click="addDrug" class="btn">新增药品</button>
      </div>

      <table class="table">
        <thead>
          <tr>
            <th>名称</th>
            <th>规格</th>
            <th>单位</th>
            <th>厂家</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="d in drugs" :key="d.id">
            <td>{{ d.name }}</td>
            <td>{{ d.specification }}</td>
            <td>{{ d.unit }}</td>
            <td>{{ d.manufacturer }}</td>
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
  const keyword = ref('')
  const name = ref('')
  const specification = ref('')
  const unit = ref('')
  const manufacturer = ref('')
  const drugs = ref([])
  //搜索
  function search(){
    loadDrugs(keyword.value)
  }

  //重置：清空关键字 + 重新加载全部
  function reset(){
    keyword.value = ''
    loadDrugs()
  }

  // 加载药品列表
  async function loadDrugs(kw='') {
    const result = await request.get('/drugs',{
      params:{keyword:kw,page:1,size:100}
    })
    if (result.code === 200) {
      drugs.value = result.data   // 药品接口返回的 data 直接是数组
    }
  }

  // 新增药品
  async function addDrug() {
    const result = await request.post('/drugs', {
      name: name.value,
      specification: specification.value,
      unit: unit.value,
      manufacturer: manufacturer.value
    })
    if (result.code === 200) {
      alert('新增成功')
      loadDrugs()   // 新增后刷新列表
    }
  }

  async function logout() {
    await request.post('/auth/logout')
    localStorage.removeItem('accessToken')
    localStorage.removeItem('role')
    localStorage.removeItem('name')
    router.push('/login')
  }

  onMounted(loadDrugs)
</script>

<style scoped>
.page { min-height: 100vh; background: #f0f2f5; }
.header { height: 60px; display: flex; justify-content: space-between; align-items: center; padding: 0 30px; background: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.title { font-size: 18px; font-weight: 600; color: #303133; }
.logout-btn { border: 1px solid #dcdfe6; border-radius: 4px; background: #fff; color: #606266; padding: 8px 16px; cursor: pointer; }
.logout-btn:hover { color: #409EFF; border-color: #409EFF; }
.content { max-width: 1300px; margin: 30px auto; padding: 30px; background: #fff; border-radius: 8px; box-shadow: 0 2px 12px rgba(0,0,0,0.06); }
h1 { font-size: 20px; color: #303133; margin: 0 0 20px; }
.form { display: flex; gap: 10px; margin-bottom: 25px; }
.input { height: 40px; padding: 0 12px; border: 1px solid #dcdfe6; border-radius: 4px; font-size: 14px; outline: none; flex: 1; }
.input:focus { border-color: #409EFF; }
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
}.btn:hover { background: #66b1ff; }
.table { width: 100%; border-collapse: collapse; }
.table th, .table td { padding: 12px 15px; text-align: left; border-bottom: 1px solid #ebeef5; }
.table thead th { background: #f5f7fa; color: #606266; font-weight: 600; }
.table tbody tr:hover { background: #ecf5ff; }
.search-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
}
</style>
