#!/usr/bin/env bash
# Run on EC2: bash ~/movie/run-prod.sh
set -euo pipefail
app_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
if [[ ! -f "$app_dir/movie-app.jar" ]]; then
  echo "movie-app.jar 파일을 이 스크립트와 같은 디렉터리에 올려주세요." >&2
  exit 1
fi
if [[ -f "$app_dir/movie-app.pid" ]] && kill -0 "$(cat "$app_dir/movie-app.pid")" 2>/dev/null; then
  echo "기존 PID가 살아 있습니다. 기존 앱인지 확인한 뒤 종료하고 다시 실행하세요." >&2
  exit 1
fi
java -version
read -r -p 'RDS endpoint: ' DB_HOST
read -r -p 'DB name [umc_movie]: ' DB_NAME
DB_NAME="${DB_NAME:-umc_movie}"
read -r -p 'DB user: ' DB_USER
read -r -s -p 'DB password: ' DB_PASSWORD; printf '\n'
read -r -p 'Frontend Origin [http://localhost:5173]: ' FRONTEND_ORIGIN
FRONTEND_ORIGIN="${FRONTEND_ORIGIN:-http://localhost:5173}"
read -r -s -p 'JWT secret (at least 32 bytes; keep the same key on restart): ' JWT_SECRET; printf '\n'
if [[ -z "$DB_HOST" || -z "$DB_USER" || -z "$DB_PASSWORD" || -z "$JWT_SECRET" ]]; then
  echo "DB 접속 정보와 JWT 키는 필수입니다." >&2
  exit 1
fi
if (( $(printf '%s' "$JWT_SECRET" | wc -c) < 32 )); then
  echo "JWT 키는 UTF-8 기준 최소 32바이트여야 합니다." >&2
  exit 1
fi
export SPRING_PROFILES_ACTIVE=prod DB_HOST DB_NAME DB_USER DB_PASSWORD FRONTEND_ORIGIN JWT_SECRET
export JWT_ACCESS_EXPIRATION="${JWT_ACCESS_EXPIRATION:-3600}"
umask 077
touch "$app_dir/movie-app.log"
chmod 600 "$app_dir/movie-app.log"
nohup java -jar "$app_dir/movie-app.jar" >> "$app_dir/movie-app.log" 2>&1 < /dev/null &
echo "$!" > "$app_dir/movie-app.pid"
echo "시작 요청 완료. PID: $(cat "$app_dir/movie-app.pid")"
echo "실제 기동 성공은 다음 로그와 HTTP 응답으로 확인하세요: $app_dir/movie-app.log"
