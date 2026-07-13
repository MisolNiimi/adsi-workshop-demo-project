# 有給休暇申請機能 — 設計

要求仕様: `docs/requirements/02-paid-leave.md`
確定日: 2026-07-13

---

## 1. ドメイン分析

### 新規ドメイン: leave（休暇申請）

既存の `correction` ドメインと同型の申請→承認→反映パターン。

### 新規 Entity

#### LeaveRequest（休暇申請）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| requester | Employee | FK, NOT NULL | 申請者 |
| approver | Employee | FK, nullable | 承認/却下した上長 |
| leaveType | LeaveType (enum) | NOT NULL | 休暇種別 |
| startDate | LocalDate | NOT NULL | 開始日 |
| endDate | LocalDate | NOT NULL | 終了日（単日の場合は startDate と同じ） |
| reason | String | nullable | 理由（任意） |
| status | LeaveStatus (enum) | NOT NULL | PENDING / APPROVED / REJECTED / CANCELLED |
| rejectReason | String | nullable | 却下理由 |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- 過去日付の申請は不可（startDate > today）
- 同一日に PENDING or APPROVED の申請が既にある場合は重複エラー
- 承認者は申請者の所属部署の上長（勤怠修正と同じ）
- 取り消し可能なのは APPROVED 状態のもののみ

#### LeaveRequestDay（休暇申請日別明細）

期間申請で各日の取得単位を保持する子テーブル。

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| leaveRequest | LeaveRequest | FK, NOT NULL | 親申請 |
| leaveDate | LocalDate | NOT NULL | 対象日 |
| leaveUnit | LeaveUnit (enum) | NOT NULL | FULL_DAY / AM_HALF / PM_HALF |

ビジネスルール:
- startDate〜endDate の全日分のレコードが必須
- 同一日に重複する明細は不可

#### Notification（アプリ内通知）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| recipient | Employee | FK, NOT NULL | 通知先ユーザー |
| type | NotificationType (enum) | NOT NULL | 通知種別 |
| title | String | NOT NULL | 通知タイトル |
| message | String | NOT NULL | 通知本文 |
| referenceId | UUID | nullable | 関連エンティティの ID（休暇申請 ID 等） |
| isRead | boolean | NOT NULL, default false | 既読フラグ |
| createdAt | Instant | NOT NULL | |

ビジネスルール:
- 通知は作成のみ（更新は isRead のみ、削除は将来対応）
- 横断的機能のため `notification` パッケージに配置

### 既存 Entity の変更

#### AttendanceRecord — フィールド追加

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| leaveType | LeaveType (enum) | nullable | null=通常出勤、非null=有給取得日 |
| leaveUnit | LeaveUnit (enum) | nullable | null=通常、FULL_DAY/AM_HALF/PM_HALF |

- 全日有給: `leaveType` と `leaveUnit=FULL_DAY` がセットされ、`clockIn`/`clockOut` は null
- 半日有給: `leaveType` と `leaveUnit=AM_HALF or PM_HALF` がセットされ、残り半日は打刻可能
- 打刻チェック: 全日有給の日 → 出勤打刻エラー

---

### Enum 定義

#### LeaveType（休暇種別）

```
ANNUAL_PAID    — 年次有給休暇
CONDOLENCE     — 慶弔休暇
SICK           — 病気休暇
REFRESH        — リフレッシュ休暇
```

#### LeaveUnit（取得単位）

```
FULL_DAY  — 全日
AM_HALF   — 午前半休（〜12:00）
PM_HALF   — 午後半休（12:00〜）
```

#### LeaveStatus（休暇申請ステータス）

```
PENDING    — 申請中
APPROVED   — 承認済み
REJECTED   — 却下
CANCELLED  — 取消済み
```

#### NotificationType（通知種別）

```
LEAVE_REQUESTED   — 休暇申請あり（上長向け）
LEAVE_APPROVED    — 休暇承認（申請者向け）
LEAVE_REJECTED    — 休暇却下（申請者向け）
LEAVE_CANCELLED   — 休暇取消（関係者向け）
```

---

### ドメイン関連図（追加分）

```
                    ┌──────────────────┐
                    │    Employee      │
                    └──┬───┬───┬───┬──┘
                       │1  │1  │1  │1
                       │   │   │   │
                    N  │   │N  │N  │  N
    ┌─────────────────┘   │   │   └────────────────────┐
    │                      │   │                        │
    ▼                      ▼   ▼                        ▼
┌───────────────┐  ┌───────────────┐  ┌──────────────────────┐
│LeaveRequest   │  │Notification   │  │ AttendanceRecord     │
│               │  │               │  │ (既存 + leave 拡張)   │
│ leaveType     │  │ type          │  │ leaveType (new)      │
│ startDate     │  │ title         │  │ leaveUnit (new)      │
│ endDate       │  │ message       │  └──────────────────────┘
│ status        │  │ isRead        │
│ approver→Emp  │  └───────────────┘
└───────┬───────┘
        │1
        │
     N  │
┌───────▼───────┐
│LeaveRequestDay│
│               │
│ leaveDate     │
│ leaveUnit     │
└───────────────┘
```

---

### パッケージ構成（追加）

```
com.example.attendance
├── leave/                 — 休暇申請（新規）
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   └── dto/
├── notification/          — アプリ内通知（新規・横断的）
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   └── dto/
└── (既存パッケージ)
```

ドメイン間の依存:
- `leave` → `employee`, `attendance`, `notification`
- `notification` → `employee`（通知先）
- `attendance` の打刻チェックが `leave` の状態を参照する（循環回避のため `attendance` → `leave` ではなく、`attendance` → `AttendanceRecord.leaveType` フィールドで判断）

---

## 2. DB 設計

### 新規テーブル

#### leave_requests（休暇申請）

```sql
CREATE TABLE leave_requests (
    id UUID PRIMARY KEY,
    requester_id UUID NOT NULL REFERENCES employees(id),
    approver_id UUID REFERENCES employees(id),
    leave_type VARCHAR(20) NOT NULL CHECK (leave_type IN ('ANNUAL_PAID', 'CONDOLENCE', 'SICK', 'REFRESH')),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(500),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    reject_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_leave_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_leave_requests_requester ON leave_requests(requester_id);
CREATE INDEX idx_leave_requests_status ON leave_requests(status);
CREATE INDEX idx_leave_requests_dates ON leave_requests(start_date, end_date);
```

#### leave_request_days（休暇申請日別明細）

```sql
CREATE TABLE leave_request_days (
    id UUID PRIMARY KEY,
    leave_request_id UUID NOT NULL REFERENCES leave_requests(id) ON DELETE CASCADE,
    leave_date DATE NOT NULL,
    leave_unit VARCHAR(10) NOT NULL CHECK (leave_unit IN ('FULL_DAY', 'AM_HALF', 'PM_HALF')),
    CONSTRAINT uq_leave_request_day UNIQUE (leave_request_id, leave_date)
);

CREATE INDEX idx_leave_request_days_date ON leave_request_days(leave_date);
```

#### notifications（アプリ内通知）

```sql
CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    recipient_id UUID NOT NULL REFERENCES employees(id),
    type VARCHAR(30) NOT NULL CHECK (type IN ('LEAVE_REQUESTED', 'LEAVE_APPROVED', 'LEAVE_REJECTED', 'LEAVE_CANCELLED')),
    title VARCHAR(200) NOT NULL,
    message VARCHAR(500) NOT NULL,
    reference_id UUID,
    is_read BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_notifications_recipient ON notifications(recipient_id, is_read);
CREATE INDEX idx_notifications_created_at ON notifications(created_at DESC);
```

### 既存テーブルの変更

#### attendance_records — カラム追加

```sql
ALTER TABLE attendance_records
    ADD COLUMN leave_type VARCHAR(20) CHECK (leave_type IN ('ANNUAL_PAID', 'CONDOLENCE', 'SICK', 'REFRESH')),
    ADD COLUMN leave_unit VARCHAR(10) CHECK (leave_unit IN ('FULL_DAY', 'AM_HALF', 'PM_HALF'));
```

- `leave_type` が非 null の場合、その日は有給取得日
- `leave_unit = FULL_DAY` かつ `leave_type` 非 null の場合、`clock_in`/`clock_out` は null 許容に変更が必要
- 既存の `clock_in NOT NULL` 制約を修正: `leave_type IS NOT NULL OR clock_in IS NOT NULL`

```sql
ALTER TABLE attendance_records
    ALTER COLUMN clock_in DROP NOT NULL;

ALTER TABLE attendance_records
    ADD CONSTRAINT chk_clock_or_leave
    CHECK (leave_type IS NOT NULL OR clock_in IS NOT NULL);
```

### Flyway マイグレーション計画

| ファイル | 内容 |
|---------|------|
| `V5__create_leave_requests.sql` | leave_requests + leave_request_days テーブル |
| `V6__create_notifications.sql` | notifications テーブル |
| `V7__add_leave_columns_to_attendance_records.sql` | attendance_records に leave_type, leave_unit 追加 + 制約変更 |

### ER 図（追加分）

```
┌────────────────────┐       ┌─────────────────────────────┐
│    employees       │       │      leave_requests         │
│                    │1    N │                             │
│                    │───────│  requester_id (FK)          │
│                    │       │  approver_id (FK)           │
│                    │       │  leave_type                 │
│                    │       │  start_date / end_date      │
│                    │       │  reason                     │
│                    │       │  status                     │
│                    │       │  reject_reason              │
│                    │       │  version                    │
└──────┬─────────────┘       └──────────────┬──────────────┘
       │1                                   │1
       │                                    │
    N  │                                 N  │
┌──────▼─────────────┐       ┌──────────────▼──────────────┐
│   notifications    │       │    leave_request_days       │
│                    │       │                             │
│  recipient_id (FK) │       │  leave_request_id (FK)      │
│  type              │       │  leave_date                 │
│  title / message   │       │  leave_unit                 │
│  reference_id      │       └─────────────────────────────┘
│  is_read           │
└────────────────────┘

attendance_records (変更):
  + leave_type (nullable)
  + leave_unit (nullable)
  clock_in → nullable (全日有給時)
```

---

## 3. API 設計

### 休暇申請 (leave)

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| POST | `/api/leaves` | 休暇申請作成 | 全ロール |
| GET | `/api/leaves` | 自分の休暇申請一覧 | 全ロール |
| GET | `/api/leaves/pending` | 承認待ち一覧 | 上長 |
| PATCH | `/api/leaves/{id}/approve` | 承認 | 上長 |
| PATCH | `/api/leaves/{id}/reject` | 却下 | 上長 |
| PATCH | `/api/leaves/{id}/cancel` | 取り消し | 全ロール |

#### POST /api/leaves

休暇を申請する。

Request:
```json
{
  "leaveType": "ANNUAL_PAID",
  "startDate": "2026-07-20",
  "endDate": "2026-07-22",
  "days": [
    { "date": "2026-07-20", "unit": "FULL_DAY" },
    { "date": "2026-07-21", "unit": "FULL_DAY" },
    { "date": "2026-07-22", "unit": "AM_HALF" }
  ],
  "reason": "夏季休暇のため"
}
```

バリデーション:
- `startDate` は明日以降
- `endDate >= startDate`
- `days` の各 `date` は startDate〜endDate の範囲内
- `days` の件数は startDate〜endDate の日数と一致
- 対象日に既に PENDING/APPROVED の申請がないこと

Response (201):
```json
{
  "id": "019059d1-...",
  "leaveType": "ANNUAL_PAID",
  "leaveTypeName": "年次有給休暇",
  "startDate": "2026-07-20",
  "endDate": "2026-07-22",
  "days": [
    { "date": "2026-07-20", "unit": "FULL_DAY" },
    { "date": "2026-07-21", "unit": "FULL_DAY" },
    { "date": "2026-07-22", "unit": "AM_HALF" }
  ],
  "reason": "夏季休暇のため",
  "status": "PENDING",
  "requesterName": "田中太郎",
  "approverName": null,
  "rejectReason": null,
  "version": 0,
  "createdAt": "2026-07-13T02:00:00Z"
}
```

Error: (400) バリデーションエラー / (409) 重複申請

#### GET /api/leaves

自分の休暇申請一覧。

Query Parameters:
- `status` (任意): `PENDING` / `APPROVED` / `REJECTED` / `CANCELLED`

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "leaveType": "ANNUAL_PAID",
    "leaveTypeName": "年次有給休暇",
    "startDate": "2026-07-20",
    "endDate": "2026-07-22",
    "days": [
      { "date": "2026-07-20", "unit": "FULL_DAY" },
      { "date": "2026-07-21", "unit": "FULL_DAY" },
      { "date": "2026-07-22", "unit": "AM_HALF" }
    ],
    "reason": "夏季休暇のため",
    "status": "PENDING",
    "requesterName": "田中太郎",
    "approverName": null,
    "rejectReason": null,
    "version": 0,
    "createdAt": "2026-07-13T02:00:00Z"
  }
]
```

#### GET /api/leaves/pending

自部署メンバーの承認待ち休暇申請一覧。上長向け。

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "requesterId": "019059a1-...",
    "requesterName": "田中太郎",
    "leaveType": "ANNUAL_PAID",
    "leaveTypeName": "年次有給休暇",
    "startDate": "2026-07-20",
    "endDate": "2026-07-22",
    "days": [
      { "date": "2026-07-20", "unit": "FULL_DAY" },
      { "date": "2026-07-21", "unit": "FULL_DAY" },
      { "date": "2026-07-22", "unit": "AM_HALF" }
    ],
    "reason": "夏季休暇のため",
    "status": "PENDING",
    "version": 0,
    "createdAt": "2026-07-13T02:00:00Z"
  }
]
```

#### PATCH /api/leaves/{id}/approve

休暇申請を承認する。承認時に対象日の AttendanceRecord に有給フラグを反映。

Request:
```json
{ "version": 0 }
```

Response (200): 更新後の休暇申請（`status: "APPROVED"`, `approverName` 設定）

承認時の副作用:
- 対象の全日について AttendanceRecord を作成（leaveType, leaveUnit を設定）
- FULL_DAY: clockIn=null, clockOut=null
- AM_HALF/PM_HALF: clockIn=null, clockOut=null（打刻は別途行う）
- 通知を申請者に送信

Error: (403) 権限なし / (409) 楽観ロックエラー

#### PATCH /api/leaves/{id}/reject

休暇申請を却下する。

Request:
```json
{
  "reason": "繁忙期のため調整をお願いします",
  "version": 0
}
```

Response (200): 更新後の休暇申請（`status: "REJECTED"`, `rejectReason` 設定）

Error: (403) 権限なし / (409) 楽観ロックエラー

#### PATCH /api/leaves/{id}/cancel

承認済みの休暇を取り消す。

Request:
```json
{ "version": 1 }
```

Response (200): 更新後の休暇申請（`status: "CANCELLED"`）

取消時の副作用:
- 対象日の AttendanceRecord から有給フラグを解除（leaveType=null, leaveUnit=null）
- 全日有給で clockIn も clockOut も null の場合はレコード削除
- 通知を関係者に送信

Error: (400) APPROVED 以外のステータス / (409) 楽観ロックエラー

---

### 通知 (notification)

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| GET | `/api/notifications` | 自分の通知一覧 | 全ロール |
| GET | `/api/notifications/unread-count` | 未読件数 | 全ロール |
| PATCH | `/api/notifications/{id}/read` | 既読にする | 全ロール |
| PATCH | `/api/notifications/read-all` | 全て既読にする | 全ロール |

#### GET /api/notifications

Query Parameters:
- `unreadOnly` (任意, default: false): 未読のみ

Response (200):
```json
[
  {
    "id": "019059e1-...",
    "type": "LEAVE_REQUESTED",
    "title": "休暇申請あり",
    "message": "田中太郎さんが 7/20〜7/22 の年次有給休暇を申請しました",
    "referenceId": "019059d1-...",
    "isRead": false,
    "createdAt": "2026-07-13T02:00:00Z"
  }
]
```

#### GET /api/notifications/unread-count

Response (200):
```json
{ "count": 3 }
```

#### PATCH /api/notifications/{id}/read

Response (200): 更新後の通知

#### PATCH /api/notifications/read-all

Response (204): No Content

---

### 既存 API の変更

#### GET /api/reports/monthly — レスポンスに有給日数追加

```json
{
  "month": "2026-07",
  "records": [
    {
      "employeeId": "...",
      "employeeName": "田中太郎",
      "departmentName": "開発部",
      "workDays": 18,
      "totalWorkMinutes": 8640,
      "totalOvertimeMinutes": 240,
      "absentDays": 0,
      "paidLeaveDays": 2.5
    }
  ]
}
```

- `paidLeaveDays`: 有給取得日数（半日は 0.5）
- `absentDays`: 有給取得日を除外して計算

#### POST /api/attendance/clock-in — 有給チェック追加

- 全日有給の日に打刻しようとした場合: 409 エラー
  - `"detail": "この日は全日有給が設定されているため、打刻できません"`

---

### エンドポイント × 権限マトリクス（追加分）

| エンドポイント | 未認証 | 一般社員 | 上長 | 管理者 |
|--------------|--------|---------|------|--------|
| POST /api/leaves | - | o | o | o |
| GET /api/leaves | - | o | o | o |
| GET /api/leaves/pending | - | - | o | - |
| PATCH /api/leaves/{id}/approve | - | - | o | - |
| PATCH /api/leaves/{id}/reject | - | - | o | - |
| PATCH /api/leaves/{id}/cancel | - | o | o | o |
| GET /api/notifications | - | o | o | o |
| GET /api/notifications/unread-count | - | o | o | o |
| PATCH /api/notifications/{id}/read | - | o | o | o |
| PATCH /api/notifications/read-all | - | o | o | o |

---

## 4. 画面設計

### 変更箇所

#### `/corrections` ページ — タブ追加

```
┌──────┬──────────────────────────────────────┐
│      │  申請管理                              │
│ サイ  │                                      │
│ ド   │  [勤怠修正]  [休暇申請]  ← タブ切替    │
│ バー  │  ──────────────────────              │
│      │                                      │
│      │  （休暇申請タブ選択時）                  │
│      │  フィルタ: [全て ▼]      [新規申請]     │
│      │                                      │
│      │  ┌──────────────────────────────────┐│
│      │  │ 種別     期間        単位  ステータス ││
│      │  │ 年次有給  7/20-7/22  2.5日  申請中  ││
│      │  │ 病気休暇  7/10       1日    承認済  ││
│      │  │ 年次有給  7/5        0.5日  却下   ││
│      │  └──────────────────────────────────┘│
└──────┴──────────────────────────────────────┘
```

#### 休暇申請フォーム（モーダル or ページ内）

```
┌──────────────────────────────────────┐
│  休暇申請                             │
│                                      │
│  休暇種別: [年次有給休暇 ▼]            │
│                                      │
│  期間: [2026-07-20] 〜 [2026-07-22]   │
│                                      │
│  ── 日別設定 ──                       │
│  7/20 (月)  [全日 ▼]                  │
│  7/21 (火)  [全日 ▼]                  │
│  7/22 (水)  [午前休 ▼]                │
│                                      │
│  理由（任意）:                         │
│  ┌────────────────────────────┐      │
│  │ 夏季休暇のため              │      │
│  └────────────────────────────┘      │
│                                      │
│  合計: 2.5 日                         │
│                                      │
│  [キャンセル]  [申請する]              │
└──────────────────────────────────────┘
```

#### `/approvals` ページ — 混在表示

```
┌──────┬──────────────────────────────────────┐
│      │  承認待ち一覧                          │
│ サイ  │                                      │
│ ド   │  ┌──────────────────────────────────┐│
│ バー  │  │ 種別  申請者   内容       理由     ││
│      │  │ 修正  田中太郎 6/14 09-18 忘れ    ││
│      │  │             [承認] [却下]          ││
│      │  │ ─────────────────────────────── ││
│      │  │ 休暇  佐藤花子 7/20-22 年次有給    ││
│      │  │             2.5日 夏季休暇        ││
│      │  │             [承認] [却下]          ││
│      │  └──────────────────────────────────┘│
└──────┴──────────────────────────────────────┘
```

- 「種別」カラムで「修正」「休暇」を区別
- 休暇申請の場合は期間・種別・日数を表示

#### ヘッダー — 通知ベル追加

```
┌──────────────────────────────────────────┐
│  [ベル🔔(3)]  田中太郎  [ログアウト]        │
└──────────────────────────────────────────┘
         │
         ▼ クリックでドロップダウン
┌──────────────────────────────────┐
│ ● 田中太郎さんが休暇を申請しました  │
│   7/20〜7/22 年次有給   5分前     │
│ ─────────────────────────────── │
│ ● 休暇申請が承認されました         │
│   7/10 病気休暇       1時間前    │
│ ─────────────────────────────── │
│        [すべて既読にする]          │
└──────────────────────────────────┘
```

---

### フロントエンド新規コンポーネント

```
packages/frontend/src/features/
├── leave/                        — 休暇申請（新規）
│   ├── LeaveForm.tsx             — 休暇申請フォーム
│   ├── LeaveList.tsx             — 自分の休暇申請一覧
│   ├── PendingLeaveList.tsx      — 承認待ち休暇一覧（上長）
│   ├── LeaveApprovalActions.tsx  — 承認/却下/取消ボタン
│   ├── DayUnitSelector.tsx       — 日別単位選択 UI
│   ├── leave-api.ts              — API クライアント
│   └── useLeaves.ts              — TanStack Query hooks
├── notification/                 — 通知（新規）
│   ├── NotificationBell.tsx      — ヘッダーのベルアイコン + バッジ
│   ├── NotificationDropdown.tsx  — 通知ドロップダウン
│   ├── NotificationItem.tsx      — 通知 1 件の表示
│   ├── notification-api.ts       — API クライアント
│   └── useNotifications.ts       — TanStack Query hooks (polling)
└── correction/                   — 既存修正
    └── (変更なし)
```

### 既存コンポーネントの変更

| ファイル | 変更内容 |
|---------|---------|
| `/corrections/page.tsx` | タブ UI 追加（勤怠修正 / 休暇申請） |
| `/approvals/page.tsx` | 休暇申請の承認も統合表示 |
| `Header.tsx` | 通知ベルアイコン追加 |
| `MonthlyReportTable` | 有給日数カラム追加 |

---

## 5. 設計判断まとめ

| 項目 | 決定 | 根拠 |
|------|------|------|
| 休暇の日別明細 | 子テーブル `leave_request_days` | 期間申請で日ごとに単位が異なるため |
| 有給の勤怠反映 | `attendance_records` にカラム追加 | 既存の勤怠集計ロジックに最小変更で統合 |
| 通知 | 別ドメイン `notification` | 横断的機能。将来的に勤怠修正にも拡張可能 |
| 打刻チェック | `AttendanceRecord.leaveType` で判断 | `leave` → `attendance` の循環依存を回避 |
| 承認キュー | 勤怠修正と混在 | 上長の確認画面を 1 つに統合（ユーザー要求） |
| clock_in の nullable 化 | ALTER で制約変更 | 全日有給はレコードのみ存在し打刻値は不要 |

---

## 次のステップ

→ `work-decomposition` スキルで Unit of Work に分割する

候補:
1. **Unit: leave** — 休暇申請の CRUD + 承認フロー + 勤怠反映
2. **Unit: notification** — アプリ内通知基盤（横断的）
3. **Unit: report-leave** — 月次集計への有給日数統合
4. **Unit: frontend-leave** — 休暇申請 UI + 承認統合
