/** 统一响应结构（04 §2.3） */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  fieldErrors: FieldErrorItem[] | null
  fileErrors: FileErrorItem[] | null
}

export interface FieldErrorItem {
  field: string
  reason: string
}

export interface FileErrorItem {
  row: number
  field: string
  reason: string
}

/** 统一分页结构（04 §2.4） */
export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  pageSize: number
}

/** 学员端站点配置（P-S01 / D4-23） */
export interface PortalSiteSettings {
  siteName: string | null
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}
