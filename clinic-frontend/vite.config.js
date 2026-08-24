import { defineConfig } from 'vite'       // Vite 的配置函数
import vue from '@vitejs/plugin-vue'      // Vue 插件，让 Vite 支持 .vue 文件

export default defineConfig({
    plugins: [vue()],                       // 启用 Vue 插件

    server: {
        port: 5173,                           // 前端开发服务器端口

        proxy: {
            // 代理：解决跨域的关键
            // 前端代码里写 /api/xxx，Vite 会自动转发到 http://localhost:8080/api/xxx
            '/api': {
                target: 'http://localhost:8080',  // 后端地址
                changeOrigin: true                // 伪装成同源请求
            }
        }
    }
})
