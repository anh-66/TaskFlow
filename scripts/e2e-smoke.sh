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

echo "============================================================"
echo "TASKFLOW E2E SMOKE TEST qua Gateway: $BASE_URL"
echo "============================================================"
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
