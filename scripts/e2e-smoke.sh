#!/usr/bin/env bash
###############################################################################
# TaskFlow E2E Smoke Test
# Chạy qua Gateway: http://localhost:8080
# Yêu cầu: curl, jq, bash
# Dừng ngay khi có bước lỗi (set -e)
###############################################################################
set -euo pipefail

BASE_URL="http://localhost:8080"

PASS=0
FAIL=0
STEP=0

log()   { echo "[$(date '+%H:%M:%S')] $*"; }
pass()  { PASS=$((PASS + 1)); log "PASS: $*"; }
fail()  { FAIL=$((FAIL + 1)); log "FAIL: $*"; echo ">>> DỪNG VÌ LỖI >>>"; exit 1; }

api_call() {
  local method="$1" path="$2" token="${3:-}" body="${4:-}"
  local cmd=(curl -s -w "\n%{http_code}" -X "$method"
    -H "Content-Type: application/json"
    -H "Accept: application/json")
  if [[ -n "$token" ]]; then
    cmd+=(-H "Authorization: Bearer $token")
  fi
  if [[ -n "$body" ]]; then
    cmd+=(-d "$body")
  fi
  cmd+=("${BASE_URL}${path}")
  "${cmd[@]}"
}

json_body() { echo "$1" | sed '$d'; }
http_code() { echo "$1" | tail -n1 | tr -d '[:space:]'; }

assert_status() {
  local expected="$1" actual="$2" name="$3"
  if [[ "$actual" == "$expected" ]]; then
    pass "$name (status $actual)"
  else
    fail "$name (expected $expected, got $actual)"
  fi
}

jq_field() { echo "$1" | jq -r "$2"; }

uri_encode() { printf '%s' "$1" | jq -sRr @uri; }

command -v curl >/dev/null 2>&1 || fail "curl chưa cài đặt"
command -v jq >/dev/null 2>&1  || fail "jq chưa cài đặt"

SUFFIX=$(date +%s)
EMAIL_A="user_a_${SUFFIX}@example.com"
EMAIL_B="user_b_${SUFFIX}@example.com"
EMAIL_C="user_c_${SUFFIX}@example.com"
PASSWORD="Password123!"
ADMIN_EMAIL="${ADMIN_EMAIL:-}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-}"
FUTURE_START="$(date -u -d '+1 day' +%Y-%m-%dT%H:%M:%S)"
FUTURE_END="$(date -u -d '+10 days' +%Y-%m-%dT%H:%M:%S)"

TOKEN_A=""
TOKEN_B=""
TOKEN_C=""
USER_ID_A=""
USER_ID_B=""
ORG_ID=""
PROJECT_ID=""
TASK_ID=""
TASK_VERSION=""
INVITE_TOKEN=""
TOKEN_ADMIN=""

echo "============================================================"
echo "TASKFLOW E2E SMOKE TEST qua Gateway: $BASE_URL"
echo "============================================================"
[[ -n "$ADMIN_EMAIL" && -n "$ADMIN_PASSWORD" ]] \
  || fail "Cần cấu hình ADMIN_EMAIL và ADMIN_PASSWORD để kiểm thử luồng xử lý report"

###############################################################################
# Bước 1-3: đăng ký người dùng smoke test
###############################################################################
for account in A B C; do
  case "$account" in
    A) email="$EMAIL_A"; full_name="Smoke User A" ;;
    B) email="$EMAIL_B"; full_name="Smoke User B" ;;
    C) email="$EMAIL_C"; full_name="Smoke User C" ;;
  esac
  STEP=$((STEP + 1))
  log "=== Bước $STEP: đăng ký người dùng $account ==="
  RAW=$(api_call POST "/api/v1/auth/register" "" \
    "{\"email\":\"$email\",\"password\":\"$PASSWORD\",\"fullName\":\"$full_name\"}")
  CODE=$(http_code "$RAW")
  BODY=$(json_body "$RAW")
  assert_status "201" "$CODE" "Đăng ký người dùng $account"
  case "$account" in
    A)
      TOKEN_A=$(jq_field "$BODY" '.accessToken')
      USER_ID_A=$(jq_field "$BODY" '.user.id')
      ;;
    B)
      TOKEN_B=$(jq_field "$BODY" '.accessToken')
      USER_ID_B=$(jq_field "$BODY" '.user.id')
      ;;
    C) TOKEN_C=$(jq_field "$BODY" '.accessToken') ;;
  esac
  [[ -n "${TOKEN_A}${TOKEN_B}${TOKEN_C}" ]] || fail "Đăng ký $account không trả access token"
done

###############################################################################
# Đăng nhập admin cấu hình qua AdminBootstrap
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: admin đăng nhập ==="
ADMIN_LOGIN_BODY=$(jq -cn --arg email "$ADMIN_EMAIL" --arg password "$ADMIN_PASSWORD" \
  '{email:$email,password:$password}')
RAW=$(api_call POST "/api/v1/auth/login" "" "$ADMIN_LOGIN_BODY")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "Admin đăng nhập"
TOKEN_ADMIN=$(jq_field "$BODY" '.accessToken')
[[ -n "$TOKEN_ADMIN" && "$TOKEN_ADMIN" != "null" ]] || fail "Admin login thiếu access token"

###############################################################################
# Admin xem thống kê và kiểm tra toàn bộ endpoint /api/v1/admin/** cho user
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: admin xem thống kê người dùng ==="
RAW=$(api_call GET "/api/v1/admin/stats/users?days=7" "$TOKEN_ADMIN" "")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "Admin xem thống kê người dùng"
echo "$BODY" | jq -e 'has("total") and has("signupsPerDay")' >/dev/null \
  || fail "Thống kê người dùng thiếu trường bắt buộc"

assert_admin_forbidden() {
  local method="$1" path="$2" body="${3:-}"
  RAW=$(api_call "$method" "$path" "$TOKEN_A" "$body")
  CODE=$(http_code "$RAW")
  assert_status "403" "$CODE" "User thường bị chặn $method $path"
}

###############################################################################
# Bước 7: A tạo organization
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A tạo organization ==="
RAW=$(api_call POST "/api/v1/organizations" "$TOKEN_A" "{\"name\":\"TaskFlow Org\",\"description\":\"Org cho smoke test\"}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "201" "$CODE" "Tạo organization"
ORG_ID=$(jq_field "$BODY" '.id')
[[ -n "$ORG_ID" && "$ORG_ID" != "null" ]] || fail "Tạo org: thiếu id"
pass "Tạo organization (orgId=$ORG_ID)"

###############################################################################
# Bước 8: A mời B vào organization
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A mời B vào organization ==="
RAW=$(api_call POST "/api/v1/organizations/${ORG_ID}/invitations" "$TOKEN_A" "{\"email\":\"$EMAIL_B\",\"role\":\"MEMBER\"}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "201" "$CODE" "Mời B"
INVITE_TOKEN=$(jq_field "$BODY" '.token')
[[ -n "$INVITE_TOKEN" && "$INVITE_TOKEN" != "null" ]] || fail "Mời B: thiếu token"
pass "Mời B vào org (invitation token lấy được)"

###############################################################################
# Bước 9: B chấp nhận invitation
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: B chấp nhận invitation ==="
ENCODED_TOKEN=$(uri_encode "$INVITE_TOKEN")
RAW=$(api_call POST "/api/v1/organizations/invitations/${ENCODED_TOKEN}/accept" "$TOKEN_B" "")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "B chấp nhận mời"
pass "B chấp nhận invitation (đã là thành viên org)"

###############################################################################
# Bước 10: A tạo project trong organization
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A tạo project ==="
RAW=$(api_call POST "/api/v1/organizations/${ORG_ID}/projects" "$TOKEN_A" \
  "{\"name\":\"Smoke Project\",\"description\":\"Project cho smoke test\",\"priority\":\"MEDIUM\",\"startDate\":\"$FUTURE_START\",\"endDate\":\"$FUTURE_END\"}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "201" "$CODE" "Tạo project"
PROJECT_ID=$(jq_field "$BODY" '.id')
[[ -n "$PROJECT_ID" && "$PROJECT_ID" != "null" ]] || fail "Tạo project: thiếu id"
pass "Tạo project (projectId=$PROJECT_ID)"

###############################################################################
# Bước 11: A thêm B vào project (PROJECT_MEMBER)
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A thêm B vào project ==="
RAW=$(api_call POST "/api/v1/projects/${PROJECT_ID}/members" "$TOKEN_A" \
  "{\"userId\":\"$USER_ID_B\",\"role\":\"MEMBER\"}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "Thêm B vào project"
pass "Thêm B vào project (role=MEMBER)"

###############################################################################
# Bước 12: A tạo task, giao cho B
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A tạo task giao cho B ==="
RAW=$(api_call POST "/api/v1/tasks" "$TOKEN_A" \
  "{\"projectId\":\"$PROJECT_ID\",\"title\":\"Smoke task\",\"description\":\"Task cho smoke test\",\"status\":\"TODO\",\"priority\":\"MEDIUM\",\"assigneeIds\":[\"$USER_ID_B\"]}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "201" "$CODE" "Tạo task"
TASK_ID=$(jq_field "$BODY" '.id')
TASK_VERSION=$(jq_field "$BODY" '.version')
[[ -n "$TASK_ID" && "$TASK_ID" != "null" ]] || fail "Tạo task: thiếu id"
[[ -n "$TASK_VERSION" && "$TASK_VERSION" != "null" ]] || fail "Tạo task: thiếu version"
pass "Tạo task (taskId=$TASK_ID, version=$TASK_VERSION, assignee=B)"

###############################################################################
# Bước 13: B đổi status task thành IN_PROGRESS
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: B đổi task thành IN_PROGRESS ==="
RAW=$(api_call PATCH "/api/v1/tasks/${TASK_ID}/status" "$TOKEN_B" \
  "{\"status\":\"IN_PROGRESS\",\"version\":$TASK_VERSION}")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "B đổi IN_PROGRESS"
TASK_VERSION=$(jq_field "$BODY" '.version')
pass "B đổi task thành IN_PROGRESS (version=$TASK_VERSION)"

###############################################################################
# Bước 14: B thử chuyển DONE -> phải nhận 403
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: B thử chuyển DONE (phải bị 403) ==="
RAW=$(api_call PATCH "/api/v1/tasks/${TASK_ID}/status" "$TOKEN_B" \
  "{\"status\":\"DONE\",\"version\":$TASK_VERSION}")
CODE=$(http_code "$RAW")
assert_status "403" "$CODE" "B đổi DONE (expect 403)"
pass "B bị chặn khi đổi DONE (403) - đúng phân quyền"

###############################################################################
# Bước 15: A xem board của project
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A xem board project ==="
RAW=$(api_call GET "/api/v1/projects/${PROJECT_ID}/board" "$TOKEN_A" "")
CODE=$(http_code "$RAW")
assert_status "200" "$CODE" "A xem board"
pass "A xem board project thành công"

###############################################################################
# Bước 16 (Bảo mật): C xem project -> 403
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP (Bảo mật): C xem project không thuộc org -> 403 ==="
RAW=$(api_call GET "/api/v1/projects/${PROJECT_ID}" "$TOKEN_C" "")
CODE=$(http_code "$RAW")
assert_status "403" "$CODE" "C xem project (expect 403)"
pass "C bị chặn xem project (403) - chống IDOR"

###############################################################################
# Bước 17 (Bảo mật): Gọi /internal qua gateway -> bị chặn
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP (Bảo mật): Gọi /internal qua gateway -> bị chặn ==="
RAW=$(api_call GET "/internal/organizations/${ORG_ID}/members/${USER_ID_B}" "$TOKEN_A" "")
CODE=$(http_code "$RAW")
if [[ "$CODE" == "404" || "$CODE" == "403" ]]; then
  pass "Gọi /internal qua gateway bị chặn (status $CODE)"
else
  fail "Gọi /internal qua gateway (expect 404/403, got $CODE)"
fi

###############################################################################
# Bước 18-21: A gửi báo cáo, admin xử lý và phản hồi
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: A gửi support report ==="
RAW=$(api_call POST "/api/v1/reports" "$TOKEN_A" \
  '{"type":"BUG","title":"Smoke test report","description":"Report created by e2e smoke test"}')
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "201" "$CODE" "A gửi support report"
REPORT_ID=$(jq_field "$BODY" '.id')
[[ -n "$REPORT_ID" && "$REPORT_ID" != "null" ]] || fail "Tạo report: thiếu id"

###############################################################################
# User thường phải bị chặn trên mọi endpoint quản trị
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: kiểm tra quyền user thường trên toàn bộ API admin ==="
assert_admin_forbidden GET "/api/v1/admin/ping"
assert_admin_forbidden GET "/api/v1/admin/users"
assert_admin_forbidden GET "/api/v1/admin/users/${USER_ID_B}"
assert_admin_forbidden POST "/api/v1/admin/users/${USER_ID_B}/lock" '{"reason":"authorization smoke check"}'
assert_admin_forbidden POST "/api/v1/admin/users/${USER_ID_B}/unlock"
assert_admin_forbidden GET "/api/v1/admin/audit-logs"
assert_admin_forbidden GET "/api/v1/admin/stats/users?days=7"
assert_admin_forbidden GET "/api/v1/admin/reports"
assert_admin_forbidden GET "/api/v1/admin/reports/${REPORT_ID}"
assert_admin_forbidden PATCH "/api/v1/admin/reports/${REPORT_ID}" '{"status":"IN_PROGRESS"}'
assert_admin_forbidden POST "/api/v1/admin/reports/${REPORT_ID}/comments" '{"content":"authorization smoke check","internal":false}'
assert_admin_forbidden GET "/api/v1/admin/stats/reports"

STEP=$((STEP + 1))
log "=== Bước $STEP: admin bắt đầu xử lý report ==="
RAW=$(api_call PATCH "/api/v1/admin/reports/${REPORT_ID}" "$TOKEN_ADMIN" \
  '{"status":"IN_PROGRESS"}')
CODE=$(http_code "$RAW")
assert_status "200" "$CODE" "Admin chuyển report sang IN_PROGRESS"

STEP=$((STEP + 1))
log "=== Bước $STEP: admin trả lời report ==="
RAW=$(api_call POST "/api/v1/admin/reports/${REPORT_ID}/comments" "$TOKEN_ADMIN" \
  '{"content":"We are investigating this report.","internal":false}')
CODE=$(http_code "$RAW")
assert_status "201" "$CODE" "Admin gửi phản hồi công khai"
RAW=$(api_call GET "/api/v1/reports/${REPORT_ID}" "$TOKEN_A" "")
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "A xem phản hồi của admin"
echo "$BODY" | jq -e 'any(.comments[]; .content == "We are investigating this report.")' >/dev/null \
  || fail "Người gửi không thấy phản hồi công khai"

STEP=$((STEP + 1))
log "=== Bước $STEP: admin đóng report ==="
RAW=$(api_call PATCH "/api/v1/admin/reports/${REPORT_ID}" "$TOKEN_ADMIN" \
  '{"status":"RESOLVED","resolutionNote":"Verified by e2e smoke test"}')
CODE=$(http_code "$RAW")
BODY=$(json_body "$RAW")
assert_status "200" "$CODE" "Admin resolve report"
[[ "$(jq_field "$BODY" '.status')" == "RESOLVED" ]] || fail "Report chưa được resolve"

###############################################################################
# Admin khóa tài khoản thường, xác nhận login bị chặn, sau đó mở khóa
###############################################################################
STEP=$((STEP + 1))
log "=== Bước $STEP: admin khóa tài khoản A ==="
RAW=$(api_call POST "/api/v1/admin/users/${USER_ID_A}/lock" "$TOKEN_ADMIN" \
  '{"reason":"E2E smoke account lock check"}')
CODE=$(http_code "$RAW")
assert_status "200" "$CODE" "Admin khóa user A"

STEP=$((STEP + 1))
log "=== Bước $STEP: tài khoản A không thể đăng nhập khi bị khóa ==="
LOGIN_BODY=$(jq -cn --arg email "$EMAIL_A" --arg password "$PASSWORD" \
  '{email:$email,password:$password}')
RAW=$(api_call POST "/api/v1/auth/login" "" "$LOGIN_BODY")
CODE=$(http_code "$RAW")
assert_status "403" "$CODE" "User A đăng nhập khi bị khóa"

STEP=$((STEP + 1))
log "=== Bước $STEP: admin mở khóa tài khoản A ==="
RAW=$(api_call POST "/api/v1/admin/users/${USER_ID_A}/unlock" "$TOKEN_ADMIN" "")
CODE=$(http_code "$RAW")
assert_status "200" "$CODE" "Admin mở khóa user A"

STEP=$((STEP + 1))
log "=== Bước $STEP: tài khoản A đăng nhập lại sau khi mở khóa ==="
RAW=$(api_call POST "/api/v1/auth/login" "" "$LOGIN_BODY")
CODE=$(http_code "$RAW")
assert_status "200" "$CODE" "User A đăng nhập sau khi mở khóa"

###############################################################################
# Kết quả tổng kết
###############################################################################
echo "============================================================"
echo "TỔNG KẾT: PASS=$PASS / FAIL=$FAIL / TOTAL=$((PASS + FAIL))"
echo "============================================================"
if [[ "$FAIL" -eq 0 ]]; then
  echo "KẾT QUẢ: PASS toàn bộ"
  exit 0
else
  echo "KẾT QUẢ: FAIL"
  exit 1
fi
