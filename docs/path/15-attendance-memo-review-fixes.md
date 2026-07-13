# 打刻メモ機能 レビュー指摘と修正方針

対象 PR: `#4 feat: 打刻メモ（備考）機能を追加`
ブランチ: `feature/issue-3-attendance-memo`
レビュー日: 2026-07-13

---

## 概要

Multi-Agent Review（Java / Security / TypeScript / Test の 4 観点）で検出された指摘事項と、それぞれの修正方針をまとめる。

---

## CRITICAL（マージ前に修正必須）

### 1. N+1 クエリ — `getDailyDetailRecords`

| 項目 | 内容 |
|------|------|
| ファイル | `packages/backend/src/main/java/com/example/attendance/report/service/ReportServiceImpl.java` |
| 該当行 | L106-124 |
| 影響 | レコード数 × 2 の追加クエリが発生し、データ量が増えると応答時間が著しく劣化 |

#### 原因

`allRecords.stream()` 内で `record.getEmployee().getName()` と `record.getEmployee().getDepartment().getName()` を呼び出している。`Employee` / `Department` ともに `FetchType.LAZY` のため、レコードごとに SELECT が走る。

#### 修正方針

`AttendanceRecordRepository` の `findByEmployeeIdInAndWorkDateBetween` に `@EntityGraph` を追加し、関連エンティティを一括フェッチする。

```java
@EntityGraph(attributePaths = {"employee", "employee.department"})
List<AttendanceRecord> findByEmployeeIdInAndWorkDateBetween(
    List<UUID> employeeIds, LocalDate start, LocalDate end);
```

---

### 2. CSV 出力で社員名・部署名がエスケープされていない

| 項目 | 内容 |
|------|------|
| ファイル | `packages/backend/src/main/java/com/example/attendance/report/service/CsvExportServiceImpl.java` |
| 該当行 | L34-36 (月次), L57-66 (日次) |
| 影響 | 名前にカンマ・改行が含まれると CSV 構造が破壊される。formula injection も未対策。 |

#### 修正方針

すべての文字列フィールドに `escapeCsv()` を適用する。

```java
// 日次 CSV (修正後)
writer.printf("%s,%s,%s,%s,%s,%d,%d,%s,%s%n",
        record.workDate(),
        escapeCsv(record.employeeName()),
        escapeCsv(record.departmentName()),
        formatTime(record.clockIn()),
        formatTime(record.clockOut()),
        record.workMinutes(),
        record.overtimeMinutes(),
        escapeCsv(record.clockInMemo()),
        escapeCsv(record.clockOutMemo()));

// 月次 CSV にも同様に適用
```

また `sanitizeFormulaInjection` に `|` (pipe) と `\r` (CR) を追加する（OWASP 推奨）。

```java
private String sanitizeFormulaInjection(String value) {
    if (value.isEmpty()) {
        return value;
    }
    char first = value.charAt(0);
    if (first == '=' || first == '+' || first == '-' || first == '@'
            || first == '\t' || first == '|' || first == '\r') {
        return "'" + value;
    }
    return value;
}
```

---

### 3. フロントエンド MemoPopover のステール状態バグ

| 項目 | 内容 |
|------|------|
| ファイル | `packages/frontend/src/features/attendance/MemoPopover.tsx` |
| 該当行 | L16-17 |
| 影響 | メモ保存後、ポップオーバーを開いたままだと古い値が表示される |

#### 原因

`useState(record.clockInMemo ?? "")` は初回レンダリング時のみ値をセットする。mutation → invalidateQueries → 再フェッチ後に props が変わっても state は更新されない。

#### 修正方針

**方法 A（推奨）**: `key` prop でレコード変更時に再マウントさせる。

```tsx
// AttendanceTable.tsx 側
<MemoPopover key={`${record.id}-${record.clockInMemo}-${record.clockOutMemo}`} record={record} />
```

**方法 B**: `useEffect` で props → state を同期する。

```tsx
useEffect(() => {
  setClockInMemo(record.clockInMemo ?? "");
  setClockOutMemo(record.clockOutMemo ?? "");
}, [record.clockInMemo, record.clockOutMemo]);
```

方法 A のほうが editing 状態もリセットされるため副作用が少ない。

---

### 4. テストカバレッジ不足（推定 50-60%、目標 80%）

| 影響 | 認可ロジック・バリデーション・CSV 出力が未検証のまま |

#### 追加すべきテスト一覧

| 対象 | テストケース |
|------|-------------|
| `AttendanceServiceTest` | `updateMemo_owner_updatesSuccessfully` |
| | `updateMemo_nonOwner_throwsForbidden` |
| | `updateMemo_blankMemo_setsNull` |
| | `clockIn_withMemo_recordsMemo` |
| | `clockOut_withMemo_recordsMemo` |
| `AttendanceControllerTest` | `updateMemo_valid_returns200` |
| | `updateMemo_tooLongMemo_returns400` |
| | `clockIn_memoOver100_returns400` |
| `CsvExportServiceTest` | `exportDailyDetailToCsv_normalData_outputsCorrectCsv` |
| | `escapeCsv_formulaInjection_prependsQuote` |
| | `escapeCsv_containsComma_wrapsInQuotes` |
| `ReportServiceTest` | `getDailyDetailRecords_returnsRecordsSortedByDateAndName` |
| `ReportControllerTest` | `getDailyCsv_admin_returns200` |
| | `getDailyCsv_nonAdmin_returns403` |
| `GlobalExceptionHandlerTest` | `constraintViolation_returns400WithErrors` |
| Frontend | `MemoPopover` の開閉・編集・保存・キャンセル |
| Frontend | `ClockButtons` メモ付き打刻 |

---

## HIGH（マージ前に修正推奨）

### 5. `@RequestParam` の `@Valid` が不要

| 項目 | 内容 |
|------|------|
| ファイル | `AttendanceController.java` L43, L50 |

`@RequestParam` の制約バリデーションは class レベルの `@Validated` と `@Size` で機能する。`@Valid` は `@RequestBody` の Bean 向けであり、ここでは不要。

#### 修正方針

```java
// Before
@Valid @Size(max = 100) @RequestParam(required = false) String memo

// After
@Size(max = 100) @RequestParam(required = false) String memo
```

---

### 6. ClockButtons のメモ状態が出勤/退勤で共有

| 項目 | 内容 |
|------|------|
| ファイル | `packages/frontend/src/features/attendance/ClockButtons.tsx` L51-52 |
| 影響 | 出勤用に入力したメモで退勤ボタンを押すと意図しないメモが退勤に付く |

#### 修正方針

出勤・退勤それぞれ独立したメモ状態を持つか、メモ入力欄のラベルに「次の打刻に添付されます」と明示する。

```tsx
// 独立した状態
const [clockInMemo, setClockInMemo] = useState("");
const [clockOutMemo, setClockOutMemo] = useState("");
```

もしくは打刻種別ごとにメモ入力欄を分ける UI に変更する。

---

### 7. AttendanceTable で複数打刻のメモが欠落

| 項目 | 内容 |
|------|------|
| ファイル | `packages/frontend/src/features/attendance/AttendanceTable.tsx` L63 |
| 影響 | 1日に複数打刻がある場合、2番目以降のレコードのメモが表示されない |

#### 修正方針

全レコードのメモを表示する。`records.filter()` で該当レコードを全件抽出し、MemoPopover に配列として渡す。

```tsx
render: (day) => {
  const recordsWithMemo = day.records.filter((r) => r.clockInMemo || r.clockOutMemo);
  if (recordsWithMemo.length === 0) return null;
  return <MemoPopover records={recordsWithMemo} />;
},
```

MemoPopover を複数レコード対応に拡張する。

---

### 8. Mutation にエラーハンドリングがない

| 項目 | 内容 |
|------|------|
| ファイル | `packages/frontend/src/features/attendance/useAttendance.ts` |
| 影響 | API 失敗時にユーザーへのフィードバックがない |

#### 修正方針

各 mutation に `onError` コールバックを追加。

```tsx
return useMutation({
  mutationFn: ...,
  onSuccess: () => { ... },
  onError: (error) => {
    toast.error("メモの更新に失敗しました");
    console.error("Memo update failed:", error);
  },
});
```

---

## MEDIUM

### 9. CSV インジェクション対策が不完全

`sanitizeFormulaInjection` で `|` と `\r` が未チェック。上記 #2 の修正に含める。

### 10. `updateMemo` の `isBlank()` セマンティクス

| 項目 | 内容 |
|------|------|
| ファイル | `AttendanceServiceImpl.java` L103, L106 |

空白文字のみの入力 `"   "` も `null` に変換される。仕様として意図的であれば問題ないが、ドキュメントに明記するか、`isEmpty()` に変更して明示的な挙動にする。

### 11. フロントエンド型の不整合

`MemoUpdateRequest` の `clockInMemo?: string | null` が `undefined` と `null` を混在させている。Backend では `null` を「変更なし」、空文字を「削除」として扱うため、フロントエンドも明示的に `null` を送る設計に統一する。

---

## LOW

| # | 内容 | 対応 |
|---|------|------|
| 12 | MemoPopover: キャンセル時にローカル state がリセットされない | `setEditing(false)` と同時に `setClockInMemo(record.clockInMemo ?? "")` を実行 |
| 13 | Service interface に `@Size` 制約がなく防御が単層 | Service メソッドにも `@Size` を追加（多層防御） |
| 14 | E2E テストなし | メモ入力→打刻→履歴表示→編集の Playwright テストを追加 |

---

## 修正の優先順位（推奨）

| 順序 | 対応 | 見積もり |
|------|------|----------|
| 1 | N+1 修正（`@EntityGraph` 追加） | 小 |
| 2 | CSV の全文字列フィールドに `escapeCsv()` 適用 + `sanitizeFormulaInjection` 強化 | 小 |
| 3 | MemoPopover ステール状態修正 | 小 |
| 4 | 新機能のユニットテスト追加 | 中 |
| 5 | ClockButtons メモ状態分離 | 小 |
| 6 | Mutation `onError` 追加 | 小 |
| 7 | AttendanceTable 複数メモ対応 | 中 |
| 8 | `@Valid` 削除・型整合 | 小 |
