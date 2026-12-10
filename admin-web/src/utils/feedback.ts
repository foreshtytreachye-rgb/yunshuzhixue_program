import { ElMessage } from 'element-plus'

/** 布局阶段的占位交互：业务功能未实现时给出统一提示。 */
export function notImplemented(feature = '该功能'): void {
  ElMessage.info(`${feature}开发中`)
}
