import axios from "axios"

const request = axios.create({
    baseURL: '/api',
    withCredentials: true   // 跨域时让浏览器带上 Cookie（refreshToken）
})

// 请求拦截器：自动带 accessToken
request.interceptors.request.use(config => {
    const token = localStorage.getItem('accessToken')
    if (token) {
        config.headers.Authorization = 'Bearer ' + token
    }
    return config
})

// 响应拦截器：401 自动刷新并重试 + 统一处理业务异常
request.interceptors.response.use(
    response => {
        const data = response.data
        // 业务异常：code 不是 200 时，统一弹提示
        if (data && data.code !== 200) {
            alert(data.message || '操作失败')
        }
        return data
    },
    async error => {
        // 401 = access token 过期了
        if (error.response && error.response.status === 401) {
            try {
                // 用原生 axios 调 refresh（不走 request，避免死循环）
                const refreshResult = await axios.post('/api/auth/refresh', {}, { withCredentials: true })
                if (refreshResult.data.code === 200) {
                    // 换到新 accessToken，存起来
                    const newToken = refreshResult.data.data.accessToken
                    localStorage.setItem('accessToken', newToken)
                    // 用新 token 重试刚才失败的请求
                    error.config.headers.Authorization = 'Bearer ' + newToken
                    return request(error.config)
                }
            } catch (e) {
                // refresh 也失败了，走下面的跳登录
            }
            // refresh 失败 → 清空，跳登录页
            localStorage.removeItem('accessToken')
            localStorage.removeItem('role')
            localStorage.removeItem('name')
            window.location.href = '/login'
        }
        return Promise.reject(error)
    }
)

export default request
