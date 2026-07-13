# Unit 09: 月次集計 — 有給日数統合

既存の月次集計（Unit 06）に有給取得日数を追加し、欠勤日数から有給日を除外する。

## 依存関係

- 依存先: Unit 06（既存の月次集計）, Unit 08（休暇申請 — AttendanceRecord の有給フラグ）
- 依存元: なし

## ユーザーストーリー

- **RPT-04**: 管理者として、月次集計に有給取得日数が含まれている
- **RPT-05**: 管理者として、有給取得日が欠勤日数から除外されている
- **RPT-06**: 管理者として、半日有給は 0.5 日としてカウントされている

## API 変更

### GET /api/reports/monthly — レスポンス拡張

追加フィールド:
- `paidLeaveDays`: 有給取得日数（半日は 0.5）

### GET /api/reports/monthly/csv — カラム追加

追加カラム: 有給日数

## 実装内容

### Backend

1. `ReportService` の月次集計ロジック修正:
   - `attendance_records` の `leave_type IS NOT NULL` をカウント
   - `leave_unit = FULL_DAY` → 1.0 日、`AM_HALF` or `PM_HALF` → 0.5 日
   - 欠勤日数の計算から有給取得日を除外
2. レスポンス DTO に `paidLeaveDays` フィールド追加
3. CSV 出力に有給日数カラム追加
4. PDF テンプレート（JasperReports）に有給日数カラム追加

### Frontend

1. `MonthlyReportTable` に有給日数カラム追加

## テストケース

| # | テスト | 種別 |
|---|--------|------|
| 1 | 月次集計 — 全日有給が 1.0 日としてカウントされる | Unit |
| 2 | 月次集計 — 半日有給が 0.5 日としてカウントされる | Unit |
| 3 | 月次集計 — 有給取得日が欠勤から除外される | Unit |
| 4 | CSV 出力 — 有給日数カラムが含まれる | Integration |
| 5 | PDF 出力 — 有給日数が帳票に含まれる | Integration |

## 完了条件

- [ ] 月次集計に有給取得日数が表示される
- [ ] 欠勤日数から有給日が除外される
- [ ] CSV/PDF に有給日数が含まれる
- [ ] テストカバレッジ 80% 以上
