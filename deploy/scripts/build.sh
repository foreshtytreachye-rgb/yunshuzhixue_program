#!/usr/bin/env bash
# ============================================================================
# 云枢智学 · 构建脚本
# ----------------------------------------------------------------------------
# 产物：
#   deploy/dist/backend/app.jar   Spring Boot 可执行 jar
#   deploy/dist/portal/           学员端静态产物（Vite）
#   deploy/dist/admin/            管理端静态产物（Vite，base=/admin/）
#
# 用法：
#   deploy/scripts/build.sh                 # 全量构建
#   deploy/scripts/build.sh --skip-backend  # 只构建两端前端
#   deploy/scripts/build.sh --skip-portal --skip-admin
#
# 依赖：Java 17、Maven（或 backend/mvnw）、Node 20、pnpm 9
# ============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DIST_DIR="$ROOT_DIR/deploy/dist"

SKIP_BACKEND=0
SKIP_PORTAL=0
SKIP_ADMIN=0

log()  { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m[WARN]\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[1;31m[ERROR]\033[0m %s\n' "$*" >&2; exit 1; }

usage() {
  sed -n '2,18p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --skip-backend) SKIP_BACKEND=1 ;;
    --skip-portal)  SKIP_PORTAL=1 ;;
    --skip-admin)   SKIP_ADMIN=1 ;;
    -h|--help)      usage; exit 0 ;;
    *) die "未知参数：$1（使用 --help 查看用法）" ;;
  esac
  shift
done

need() {
  command -v "$1" >/dev/null 2>&1 || die "未找到命令 $1，请先安装"
}

mkdir -p "$DIST_DIR"

# ---------------------------------------------------------------- 后端 ----
if [[ "$SKIP_BACKEND" -eq 0 ]]; then
  [[ -d "$ROOT_DIR/backend" ]] || die "缺少 backend/ 目录（可加 --skip-backend 跳过）"
  if [[ -x "$ROOT_DIR/backend/mvnw" ]]; then
    MVN="$ROOT_DIR/backend/mvnw"
  else
    need mvn
    MVN="mvn"
  fi
  log "构建后端（Maven clean package）"
  (cd "$ROOT_DIR/backend" && "$MVN" -B clean package -DskipTests)

  JAR="$(find "$ROOT_DIR/backend/target" -maxdepth 1 -type f -name '*.jar' \
        ! -name '*-sources.jar' ! -name '*.original' | head -n 1)"
  [[ -n "$JAR" ]] || die "未在 backend/target 找到可执行 jar"
  rm -rf "$DIST_DIR/backend"
  mkdir -p "$DIST_DIR/backend"
  cp "$JAR" "$DIST_DIR/backend/app.jar"
  log "后端产物：deploy/dist/backend/app.jar（$(basename "$JAR")）"
else
  warn "跳过后端构建"
fi

# -------------------------------------------------------------- 前端 ----
build_frontend() {
  local name="$1" dir="$2" base="$3"
  [[ -d "$dir" ]] || die "缺少 ${dir#"$ROOT_DIR"/} 目录（可加 --skip-${name} 跳过）"
  need pnpm

  log "安装并构建 ${name}（base=${base}）"
  if [[ -f "$dir/pnpm-lock.yaml" ]]; then
    (cd "$dir" && pnpm install --frozen-lockfile)
  else
    warn "$name 未发现 pnpm-lock.yaml，使用 pnpm install（不锁定依赖）"
    (cd "$dir" && pnpm install)
  fi

  # 管理端部署在 /admin 下，构建时必须带 base=/admin/
  if [[ "$name" == "admin" ]]; then
    (cd "$dir" && pnpm build -- --base=/admin/)
  else
    (cd "$dir" && pnpm build)
  fi

  [[ -d "$dir/dist" ]] || die "$name 构建失败：未生成 ${dir#"$ROOT_DIR"/}/dist"
  rm -rf "$DIST_DIR/$name"
  cp -R "$dir/dist" "$DIST_DIR/$name"
  log "$name 产物：deploy/dist/$name/"
}

if [[ "$SKIP_PORTAL" -eq 0 ]]; then
  build_frontend portal "$ROOT_DIR/portal-web" "/"
else
  warn "跳过学员端构建"
fi

if [[ "$SKIP_ADMIN" -eq 0 ]]; then
  build_frontend admin "$ROOT_DIR/admin-web" "/admin/"
else
  warn "跳过管理端构建"
fi

# -------------------------------------------------------------- 汇总 ----
log "构建完成，产物清单："
find "$DIST_DIR" -maxdepth 2 -mindepth 1 -print | sed "s#^$ROOT_DIR/##" | sort
