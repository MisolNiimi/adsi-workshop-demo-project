# Unit 08: 休暇申請

休暇申請の作成・承認・却下・取消。承認時に勤怠データへ有給フラグを反映する。

## 依存関係

- 依存先: Unit 00（共通基盤）, Unit 02（社員 — 申請者・承認者）, Unit 03（認証）, Unit 04（打刻 — AttendanceRecord 有給反映）, Unit 07（通知送信）
- 依存元: Unit 09（月次集計で有給日数を参照）
- **Unit 07（通知）とは並列実装可能**（Service interface のみ利用）

## ユーザーストーリー

- **LEAVE-01**: 社員として、休暇申請を作成できる（種別・期間・日別単位・理由）
- **LEAVE-02**: 社員として、複数日にまたがる休暇を 1 件で申請できる
- **LEAVE-03**: 社員として、半日休暇（午前休・午後休）を指定できる
- **LEAVE-04**: 社員として、期間申請で日ごとに全日/午前休/午後休を指定できる
- **LEAVE-05**: 社員として、自分の休暇申請の状態を確認できる
- **LEAVE-06**: 上長として、部署メンバーの休暇申請を承認/却下できる
- **LEAVE-07**: 社員として、承認済みの休暇を取り消せる
- **LEAVE-08**: 承認時に対象日の勤怠データに有給フラグが反映される
- **LEAVE-09**: 全日有給の日に打刻しようとするとエラーになる
- **LEAVE-10**: 過去日付の申請は不可
- **LEAVE-11**: 同一日に重複申請は不可
- **LEAVE-12**: 楽観ロックで競合を検出する

## テーブル

### leave_requests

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

### leave_request_days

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

### attendance_records — カラム追加

```sql
ALTER TABLE attendance_records
    ADD COLUMN leave_type VARCHAR(20) CHECK (leave_type IN ('ANNUAL_PAID', 'CONDOLENCE', 'SICK', 'REFRESH')),
    ADD COLUMN leave_unit VARCHAR(10) CHECK (leave_unit IN ('FULL_DAY', 'AM_HALF', 'PM_HALF'));

ALTER TABLE attendance_records
    ALTER COLUMN clock_in DROP NOT NULL;

ALTER TABLE attendance_records
    ADD CONSTRAINT chk_clock_or_leave
    CHECK (leave_type IS NOT NULL OR clock_in IS NOT NULL);
```

Flyway:
- `V5__create_leave_requests.sql` — leave_requests + leave_request_days
- `V7__add_leave_columns_to_attendance_records.sql` — attendance_records の変更

## API

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| POST | `/api/leaves` | 休暇申請作成 | 全ロール |
| GET | `/api/leaves` | 自分の申請一覧 | 全ロール |
| GET | `/api/leaves/pending` | 承認待ち一覧 | 上長 |
| PATCH | `/api/leaves/{id}/approve` | 承認 | 上長 |
| PATCH | `/api/leaves/{id}/reject` | 却下 | 上長 |
| PATCH | `/api/leaves/{id}/cancel` | 取消 | 全ロール |

## 画面

| パス | ページ | コンポーネント |
|------|--------|--------------|
| `/corrections` | 申請管理（タブ追加） | タブ切替 UI + `LeaveList` |
| `/corrections` 休暇タブ | 休暇申請フォーム | `LeaveForm`, `DayUnitSelector` |
| `/approvals` | 承認待ち（混在表示） | `PendingLeaveList`, `LeaveApprovalActions` |

## Backend 実装順序（TDD）

1. Flyway `V5__create_leave_requests.sql`
2. Flyway `V7__add_leave_columns_to_attendance_records.sql`
3. Entity: `LeaveRequest`, `LeaveRequestDay`
4. Enum: `LeaveType`, `LeaveUnit`, `LeaveStatus`
5. Repository テスト → Repository: `LeaveRequestRepository`, `LeaveRequestDayRepository`
6. Service interface: `LeaveService`
7. Service テスト → Service 実装: `LeaveServiceImpl`
   - create: バリデーション（過去日付、重複チェック）+ 保存 + 通知送信
   - findByRequester: ステータスフィルタ
   - findPending: 部署の上長向け
   - approve: 権限チェック + version チェック + ステータス変更 + AttendanceRecord 有給反映 + 通知送信
   - reject: 権限チェック + version チェック + ステータス変更 + 通知送信
   - cancel: ステータスチェック（APPROVED のみ） + version チェック + 有給フラグ解除 + 通知送信
8. Controller テスト → Controller: `LeaveController`
9. AttendanceService 打刻チェック修正（全日有給の日は打刻不可）

## Frontend 実装順序

1. 型定義 + API クライアント: `leave-api.ts`
2. Hooks: `useLeaves.ts`
3. `LeaveForm.tsx` + `DayUnitSelector.tsx`
4. `LeaveList.tsx`
5. `PendingLeaveList.tsx` + `LeaveApprovalActions.tsx`
6. `/corrections/page.tsx` タブ UI 統合
7. `/approvals/page.tsx` 混在表示統合

## テストケース

### Backend

| # | テスト | 種別 |
|---|--------|------|
| 1 | 休暇申請作成 — 正常（単日・全日） | Unit |
| 2 | 休暇申請作成 — 正常（期間・半日混合） | Unit |
| 3 | 休暇申請作成 — 過去日付エラー | Unit |
| 4 | 休暇申請作成 — 重複申請エラー | Unit |
| 5 | 自分の申請一覧取得 | Unit |
| 6 | 自分の申請一覧 — ステータスフィルタ | Unit |
| 7 | 承認待ち一覧 — 部署メンバーのみ | Unit |
| 8 | 承認 — 正常（勤怠データ反映確認） | Unit |
| 9 | 承認 — 他部署エラー | Unit |
| 10 | 承認 — 上長自己承認 | Unit |
| 11 | 承認 — 楽観ロックエラー | Unit |
| 12 | 却下 — 正常 | Unit |
| 13 | 却下 — 理由必須 | Unit |
| 14 | 取消 — APPROVED から CANCELLED | Unit |
| 15 | 取消 — PENDING からは不可 | Unit |
| 16 | 取消 — 有給フラグ解除確認 | Unit |
| 17 | 打刻チェック — 全日有給の日に打刻不可 | Unit |
| 18 | 打刻チェック — 半日有給の日は打刻可能 | Unit |
| 19 | Controller — 全エンドポイントの HTTP ステータス | WebMvc |

### Frontend

| # | テスト | 種別 |
|---|--------|------|
| 1 | 休暇申請フォーム — 入力→送信 | Component |
| 2 | 日別単位選択 — 期間変更で行が更新される | Component |
| 3 | 休暇一覧 — ステータスフィルタ動作 | Component |
| 4 | 承認アクション — 承認/却下ボタン | Component |
| 5 | タブ切り替え — 勤怠修正/休暇申請 | Component |

## ビジネスルール

| # | ルール |
|---|--------|
| BR-01 | startDate は翌日以降（過去日付不可） |
| BR-02 | 同一日に PENDING or APPROVED の申請が既にある場合は重複エラー |
| BR-03 | 承認者 = 申請者の所属部署の上長（上長は自己承認） |
| BR-04 | 全日有給の日は出勤打刻不可 |
| BR-05 | 半日有給の日は打刻可能 |
| BR-06 | 取消可能なのは APPROVED のみ |
| BR-07 | version による楽観ロック |
| BR-08 | 理由は任意（空文字 or null 許可） |
| BR-09 | 却下理由は必須 |
| BR-10 | 承認時に AttendanceRecord を作成（有給フラグ付き） |
| BR-11 | 取消時に AttendanceRecord の有給フラグ解除（空なら削除） |

## 完了条件

- [ ] 休暇申請の CRUD + 承認/却下/取消が動作する
- [ ] 承認時に勤怠データへ有給フラグが反映される
- [ ] 全日有給の日に打刻がブロックされる
- [ ] UI でタブ切替・フォーム・承認操作が動作する
- [ ] 通知が送信される（Unit 07 連携）
- [ ] テストカバレッジ 80% 以上
