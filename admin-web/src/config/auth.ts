/**
 * 开发预览开关：仅 .env.development 打开，用于尚未实现登录时查看后台布局。
 * 生产构建（.env.production）恒为 false，不产生免登录入口。
 */
export const AUTH_BYPASS = import.meta.env.VITE_AUTH_BYPASS === 'true'
