#!/usr/bin/env bash
# ============================================================================
# 云枢智学 · 部署脚本（产物上传 + 可选远程重启）
# ----------------------------------------------------------------------------
# 前置：先执行 deploy/scripts/build.sh 生成 deploy/dist
#
# 必填环境变量：
#   DEPLOY_HOST        目标服务器（IP 或域名）
# 可选环境变量：
#   DEPLOY_USER        登录用户，默认 root
#   DEPLOY_PORT        SSH 端口，默认 22
#   DEPLOY_PATH        远端部署目录，默认 /opt/yszx
#   SSH_KEY            SSH 私钥路径（可选）
#   REMOTE_RESTART_CMD 上传完成后的远程命令；不填则只上传、不重启
#
# 示例：
#   DEPLOY_HOST=1.2.3.4 DEPLOY_PATH=/opt/yszx \
#   REMOTE_RESTART_CMD='sudo cp deploy/nginx/nginx.conf /etc/nginx/nginx.conf && sudo nginx -s reload && sudo systemctl restart yszx-backend' \
#   deploy/scripts/deploy.sh
#
# 用法：
#   deploy/scripts/deploy.sh --dry-run   # 只打印将执行的命令
# ============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DIST_DIR="$ROOT_DIR/deploy/dist"

DEPLOY_HOST="${DEPLOY_HOST:-}"
DEPLOY_USER="${DEPLOY_USER:-root}"
DEPLOY_PORT="${DEPLOY_PORT:-22}"
DEPLOY_PATH="${DEPLOY_PATH:-/opt/yszx}"
SSH_KEY="${SSH_KEY:-}"
REMOTE_RESTART_CMD="${REMOTE_RESTART_CMD:-}"
DRY_RUN=0

log()  { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m[WARN]\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[1;31m[ERROR]\033[0m %s\n' "$*" >&2; exit 1; }

usage() {
  sed -n '2,26p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run) DRY_RUN=1 ;;
    -h|--help) usage; exit 0 ;;
    *) die "未知参数：$1（使用 --help 查看用法）" ;;
  esac
  shift
done

[[ -n "$DEPLOY_HOST" ]] || die "请设置 DEPLOY_HOST（目标服务器）"
[[ -d "$DIST_DIR" ]] || die "未找到 deploy/dist，请先执行 deploy/scripts/build.sh"
[[ -f "$ROOT_DIR/deploy/docker-compose.yml" ]] || die "缺少 deploy/docker-compose.yml"
[[ -f "$ROOT_DIR/deploy/nginx/nginx.conf" ]] || die "缺少 deploy/nginx/nginx.conf"

command -v rsync >/dev/null 2>&1 || die "未找到 rsync"
command -v ssh   >/dev/null 2>&1 || die "未找到 ssh"

SSH_OPTS=(-p "$DEPLOY_PORT" -o StrictHostKeyChecking=accept-new
          -o ControlMaster=auto -o ControlPath=/tmp/yszx-ssh-%h-%p-%r -o ControlPersist=60)
[[ -n "$SSH_KEY" ]] && SSH_OPTS+=(-i "$SSH_KEY")
RSYNC_SSH="ssh -p $DEPLOY_PORT -o StrictHostKeyChecking=accept-new -o ControlMaster=auto -o ControlPath=/tmp/yszx-ssh-%h-%p-%r -o ControlPersist=60"
[[ -n "$SSH_KEY" ]] && RSYNC_SSH="$RSYNC_SSH -i $SSH_KEY"
REMOTE="$DEPLOY_USER@$DEPLOY_HOST"

run() {
  if [[ "$DRY_RUN" -eq 1 ]]; then
    printf '[dry-run] %s\n' "$*"
  else
    "$@"
  fi
}

log "目标：$REMOTE:$DEPLOY_PATH"
[[ "$DRY_RUN" -eq 1 ]] && warn "dry-run 模式：仅打印命令，不执行"

log "准备远端目录"
run ssh "${SSH_OPTS[@]}" "$REMOTE" "mkdir -p '$DEPLOY_PATH/dist' '$DEPLOY_PATH/deploy/nginx/conf.d'"

log "上传构建产物（deploy/dist）"
run rsync -az --delete -e "$RSYNC_SSH" "$DIST_DIR/" "$REMOTE:$DEPLOY_PATH/dist/"

log "上传 Nginx 配置与 Compose 文件"
run rsync -az -e "$RSYNC_SSH" "$ROOT_DIR/deploy/nginx/" "$REMOTE:$DEPLOY_PATH/deploy/nginx/"
run rsync -az -e "$RSYNC_SSH" "$ROOT_DIR/deploy/docker-compose.yml" "$REMOTE:$DEPLOY_PATH/deploy/"

# 注意：deploy/env/.env 含口令，不随部署包上传；请在服务器上单独维护。

if [[ -n "$REMOTE_RESTART_CMD" ]]; then
  log "执行远程重启命令"
  run ssh "${SSH_OPTS[@]}" "$REMOTE" "cd '$DEPLOY_PATH' && $REMOTE_RESTART_CMD"
else
  warn "未设置 REMOTE_RESTART_CMD：产物已上传，但未重启服务"
  cat <<'EOF'
  在服务器上按需执行（示例）：
    sudo cp deploy/nginx/nginx.conf /etc/nginx/nginx.conf
    sudo cp deploy/nginx/conf.d/site.conf /etc/nginx/conf.d/site.conf
    sudo nginx -t && sudo nginx -s reload
    sudo systemctl restart yszx-backend     # 按实际进程管理方式调整
  也可直接设置 REMOTE_RESTART_CMD 后重跑本脚本。
EOF
fi

log "部署流程结束"
