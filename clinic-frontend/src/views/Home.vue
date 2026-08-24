<template>
  <div class="page">
    <header class="header">
      <span class="title">🏥 诊所管理系统</span>
      <div class="header-right">
        <span class="role-tag">{{ roleName }}</span>
        <button @click="logout" class="logout-btn">退出登录</button>
      </div>
    </header>

    <div class="content">
      <h1>欢迎，{{ doctorName }}</h1>
      <p class="welcome">当前身份：{{ roleName }}，请选择要使用的功能</p>

      <div class="menu-grid">
        <div
          v-for="m in menus"
          :key="m.name"
          class="menu-card"
          :class="{ disabled: !m.path }"
          @click="m.path && router.push(m.path)"
        >
          <div class="icon">{{ m.icon }}</div>
          <div class="name">{{ m.name }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, computed } from "vue";
  import { useRouter } from "vue-router";
  import request from "../api/request.js";

  const router = useRouter()

  // 从本地存储读取当前角色
  const role = ref(localStorage.getItem('role') || '')
  // 读取当前登录医生姓名
  const doctorName = ref(localStorage.getItem('name') || '')

  // 角色中文名映射
  const roleName = computed(() => {
    const map = {
      DOCTOR: '医生',
      PHARMACIST: '药房人员',
      ADMIN: '管理员'
    }
    return map[role.value] || '未知'
  })

  // 医生菜单
  const doctorMenus = [
    { name: '患者管理', icon: '👤', path: '/patients' },
    { name: '接诊挂号', icon: '📋', path: '/admission' },
    { name: '电子病历', icon: '📄', path: '/dossier' },
    { name: '开具处方', icon: '📝', path: '/prescription' },
  ]

  // 药房菜单
  const pharmacistMenus = [
    { name: '药品目录', icon: '💊', path: '/drug' },
    { name: '库存管理', icon: '📦', path: '/stock' },
    { name: '收费管理', icon: '💰', path: '/pay' },
    { name: '发药确认', icon: '💉', path: '/dispense' },
  ]

  // 根据角色返回对应菜单
  const menus = computed(() => {
    if (role.value === 'ADMIN') return [...doctorMenus, ...pharmacistMenus]
    if (role.value === 'DOCTOR') return doctorMenus
    if (role.value === 'PHARMACIST') return pharmacistMenus
    return []
  })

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

.header-right {
  display: flex;
  align-items: center;
  gap: 15px;
}

.role-tag {
  background: #ecf5ff;
  color: #409EFF;
  padding: 4px 12px;
  border-radius: 12px;
  font-size: 13px;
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
  max-width: 900px;
  margin: 40px auto;
  padding: 0 20px;
}

h1 {
  font-size: 24px;
  color: #303133;
  margin: 0;
}

.welcome {
  color: #909399;
  margin: 10px 0 30px;
}

.menu-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
}

.menu-card {
  background: #fff;
  border-radius: 8px;
  padding: 30px 20px;
  text-align: center;
  cursor: pointer;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  transition: transform 0.2s, box-shadow 0.2s;
}
.menu-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.1);
}

.menu-card.disabled {
  cursor: not-allowed;
  opacity: 0.55;
}
.menu-card.disabled:hover {
  transform: none;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}

.icon {
  font-size: 36px;
  margin-bottom: 12px;
}

.name {
  font-size: 15px;
  color: #303133;
}
</style>
