<template>
  <div class="login-page">
    <div class="login-card">
      <div class="logo">🏥</div>
      <h1>诊所管理系统</h1>
      <p class="subtitle">请登录您的账号</p>
      <input v-model="phone" placeholder="手机号" class="input" />
      <input v-model="password" type="password" placeholder="密码" class="input" />
      <button @click="login" class="login-btn">登录</button>
    </div>
  </div>
</template>

<script setup>
  import {ref} from "vue";
  import {useRouter} from "vue-router";
  import request from "../api/request.js";
  const phone = ref('')
  const password = ref('')
  const router = useRouter()
  async function login(){
    const result = await request.post('/auth/login',{
      phone : phone.value,
      password : password.value
    })
    if (result.code === 200){
      localStorage.setItem('accessToken', result.data.accessToken)   // token → accessToken
      localStorage.setItem('role', result.data.role)
      localStorage.setItem('name', result.data.name)
      router.push('/home')
    }
  }
</script>

<style scoped>
/* 浅灰背景 */
.login-page {
  height: 100vh;
  display: flex;
  justify-content: center;
  align-items: center;
  background: #f0f2f5;
}

/* 白色卡片 */
.login-card {
  width: 380px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  padding: 40px 35px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.logo {
  text-align: center;
  font-size: 40px;
}

h1 {
  text-align: center;
  font-size: 22px;
  margin: 0;
  color: #303133;
}

.subtitle {
  text-align: center;
  color: #909399;
  margin: 0 0 10px;
  font-size: 14px;
}

.input {
  height: 42px;
  padding: 0 14px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  font-size: 14px;
  outline: none;
  transition: border-color 0.2s;
}
.input:focus {
  border-color: #409EFF;
}

.login-btn {
  height: 42px;
  border: none;
  border-radius: 4px;
  background: #409EFF;
  color: #fff;
  font-size: 15px;
  cursor: pointer;
  transition: background 0.2s;
}
.login-btn:hover {
  background: #66b1ff;
}
</style>
