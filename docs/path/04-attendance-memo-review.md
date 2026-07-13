# 打刻メモ機能 コードレビュー結果

対象ブランチ: `feature/issue-3-attendance-memo`
対象コミット: `d21656e feat: 打刻メモ（備考）機能を追加 (#3)`
レビュー日: 2026-07-13

---

## 指摘事項

### 1. 出勤/退勤メモのバリデーション不足

| 項目 | 内容 |
|------|------|
| 重大度 | HIGH |
| ファイル | `packages/backend/src/main/java/com/example/attendance/attendance/controller/AttendanceController.java` |
| 該当行 | L40, L47 |

#### 内容

`clockIn` / `clockOut` エンドポイントの `@RequestParam memo` に `@Size(max = 100)` が付与されていない。
`MemoUpdateRequest`（PATCH）にはバリデーションがあるが、打刻時の memo パラメータにはない。

#### 影響

100文字を超える memo が送信されると、DB カラム制約 `VARCHAR(100)` に違反し、500 Internal Server Error が返る。
本来は 400 Bad Request として適切なエラーメッセージを返すべき。
400にしてください。

---

### 2. CSV インジェクションリスク

| 項目 | 内容 |
|------|------|
| 重大度 | MEDIUM |
| ファイル | `packages/backend/src/main/java/com/example/attendance/report/service/CsvExportServiceImpl.java` |
| 該当行 | L81-L88 (`escapeCsv` メソッド) |

#### 内容

`escapeCsv()` はカンマ・改行・ダブルクォートをエスケープしているが、`=`, `+`, `-`, `@`, `\t` で始まるセルへの対策がない。

#### 影響

ユーザーが memo に `=cmd|'/C calc'!A0` 等の数式を入力し、管理者が CSV を Excel で開くと数式インジェクション（CSV Injection）が成立する可能性がある。

#### 対策案

- セル値の先頭が危険文字の場合、シングルクォート `'` を前置する
- または `="..."` 形式でラップする
配置する。

---

### 3. 1日に複数打刻がある場合、メモが最初のレコードしか表示されない

| 項目 | 内容 |
|------|------|
| 重大度 | LOW |
| ファイル | `packages/frontend/src/features/attendance/AttendanceTable.tsx` |
| 該当行 | L63 |

#### 内容

メモ列の描画で `day.records.find(r => r.clockInMemo || r.clockOutMemo)` を使い、最初にメモが見つかったレコードのみ `MemoPopover` に渡している。

#### 影響

1日に複数の出退勤がある場合（午前半休後の再出勤など）、2番目以降のレコードに付いたメモが UI 上で確認できない。
問題なし
---

## 問題なし（確認済み）

- `updateMemo` での所有者チェック（他人のメモを編集できない）
- `@Version` による楽観ロック
- SecurityConfig で `PATCH /api/attendance/*/memo` が `authenticated()` になっている
- フロントエンドの型定義とバックエンド DTO が整合している
- TypeScript 型チェック通過
- 勤怠関連のユニットテストすべて通過（170件中169件 pass、失敗1件は無関係の PdfExportServiceTest）
- Flyway マイグレーション `V5__add_attendance_memo.sql` の内容は適切
