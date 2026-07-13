# Unit 07: アプリ内通知

アプリ内通知の基盤機能。横断的に利用される。

## 依存関係

- 依存先: Unit 00（共通基盤）, Unit 02（社員 — 通知先）, Unit 03（認証）
- 依存元: Unit 08（休暇申請から通知を送信）
- **Unit 08 と並列実装可能**（Unit 08 は通知 Service interface を利用するだけ）

## ユーザーストーリー

- **NOTIF-01**: ユーザーとして、ヘッダーのベルアイコンで未読通知件数を確認したい
- **NOTIF-02**: ユーザーとして、通知ドロップダウンで通知一覧を確認したい
- **NOTIF-03**: ユーザーとして、通知を既読にしたい
- **NOTIF-04**: ユーザーとして、すべての通知を一括既読にしたい

## テーブル

### notifications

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

Flyway: `V6__create_notifications.sql`

## API

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| GET | `/api/notifications` | 自分の通知一覧 | 全ロール |
| GET | `/api/notifications/unread-count` | 未読件数 | 全ロール |
| PATCH | `/api/notifications/{id}/read` | 既読にする | 全ロール |
| PATCH | `/api/notifications/read-all` | 全て既読にする | 全ロール |

## 画面

| パス | ページ | コンポーネント |
|------|--------|--------------|
| 全ページ（ヘッダー） | — | `NotificationBell`, `NotificationDropdown`, `NotificationItem` |

## Backend 実装順序（TDD）

1. Flyway `V6__create_notifications.sql`
2. Entity: `Notification`, Enum: `NotificationType`
3. Repository: `NotificationRepository`
4. Service interface: `NotificationService`
5. Service テスト → Service 実装: `NotificationServiceImpl`
6. Controller テスト → Controller: `NotificationController`

## Frontend 実装順序

1. 型定義 + API クライアント: `notification-api.ts`
2. Hooks: `useNotifications.ts`（polling で未読件数取得）
3. `NotificationBell.tsx` → `NotificationDropdown.tsx` → `NotificationItem.tsx`
4. `Header.tsx` にベルアイコン統合

## テストケース

### Backend

| # | テスト | 種別 |
|---|--------|------|
| 1 | 通知一覧取得 — 自分宛の通知のみ返る | Unit |
| 2 | 未読件数取得 — 未読のみカウント | Unit |
| 3 | 既読にする — isRead が true になる | Unit |
| 4 | 全て既読 — 自分の未読が全て既読に | Unit |
| 5 | 他人の通知は操作不可 | Unit |
| 6 | 通知作成（内部メソッド） | Unit |

### Frontend

| # | テスト | 種別 |
|---|--------|------|
| 1 | 未読バッジに件数が表示される | Component |
| 2 | ドロップダウンに通知一覧が表示される | Component |
| 3 | 通知クリックで既読になる | Component |
| 4 | 「すべて既読」で全通知が既読に | Component |

## 完了条件

- [ ] 通知の CRUD が動作する
- [ ] ヘッダーにベルアイコン + 未読バッジが表示される
- [ ] 既読/未読管理が動作する
- [ ] テストカバレッジ 80% 以上
