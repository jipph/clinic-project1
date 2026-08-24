// 防抖工具：连续触发时，只在停止 delay 毫秒后执行最后一次
export function debounce(fn, delay = 1000) {
  let timer = null
  return function (...args) {
    clearTimeout(timer)                 // 清除上一次的定时器
    timer = setTimeout(() => fn(...args), delay)  // 重新计时
  }
}
