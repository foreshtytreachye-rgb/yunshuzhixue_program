import { onUnmounted, ref } from 'vue'

/** 验证码倒计时（60 秒），登录/注册/找回密码共用。 */
export function useCountdown(seconds = 60) {
  const remaining = ref(0)
  let timer: ReturnType<typeof setInterval> | null = null

  function stop(): void {
    if (timer) {
      clearInterval(timer)
      timer = null
    }
  }

  function start(): void {
    if (timer) return
    remaining.value = seconds
    timer = setInterval(() => {
      remaining.value -= 1
      if (remaining.value <= 0) stop()
    }, 1000)
  }

  onUnmounted(stop)

  return {
    remaining,
    running: () => remaining.value > 0,
    start,
    stop
  }
}
