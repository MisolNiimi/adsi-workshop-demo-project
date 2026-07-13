"use client";

import { MessageSquareText, Pencil } from "lucide-react";
import { useEffect, useState } from "react";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import type { AttendanceRecordResponse } from "./attendance-api";
import { useUpdateMemo } from "./useAttendance";

interface MemoPopoverProps {
  records: AttendanceRecordResponse[];
}

function MemoEditor({ record, onDone }: { record: AttendanceRecordResponse; onDone: () => void }) {
  const [clockInMemo, setClockInMemo] = useState(record.clockInMemo ?? "");
  const [clockOutMemo, setClockOutMemo] = useState(record.clockOutMemo ?? "");
  const updateMemoMutation = useUpdateMemo();

  useEffect(() => {
    setClockInMemo(record.clockInMemo ?? "");
    setClockOutMemo(record.clockOutMemo ?? "");
  }, [record.clockInMemo, record.clockOutMemo]);

  const handleSave = () => {
    updateMemoMutation.mutate(
      {
        recordId: record.id,
        request: { clockInMemo: clockInMemo || null, clockOutMemo: clockOutMemo || null },
      },
      { onSuccess: () => onDone() },
    );
  };

  const handleCancel = () => {
    setClockInMemo(record.clockInMemo ?? "");
    setClockOutMemo(record.clockOutMemo ?? "");
    onDone();
  };

  return (
    <div className="space-y-3">
      <span className="text-sm font-medium">メモ編集</span>
      <div>
        <label className="text-xs text-muted-foreground">
          出勤メモ
          <textarea
            value={clockInMemo}
            onChange={(e) => setClockInMemo(e.target.value)}
            maxLength={100}
            rows={2}
            className="mt-1 w-full rounded-md border px-2 py-1 text-sm resize-none focus:outline-none focus:ring-2 focus:ring-ring"
          />
        </label>
      </div>
      {record.clockOut && (
        <div>
          <label className="text-xs text-muted-foreground">
            退勤メモ
            <textarea
              value={clockOutMemo}
              onChange={(e) => setClockOutMemo(e.target.value)}
              maxLength={100}
              rows={2}
              className="mt-1 w-full rounded-md border px-2 py-1 text-sm resize-none focus:outline-none focus:ring-2 focus:ring-ring"
            />
          </label>
        </div>
      )}
      <div className="flex justify-end gap-2">
        <button
          type="button"
          onClick={handleCancel}
          className="rounded px-3 py-1 text-sm border hover:bg-muted"
        >
          キャンセル
        </button>
        <button
          type="button"
          onClick={handleSave}
          disabled={updateMemoMutation.isPending}
          className="rounded px-3 py-1 text-sm bg-primary text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
        >
          保存
        </button>
      </div>
    </div>
  );
}

export function MemoPopover({ records }: MemoPopoverProps) {
  const [editingRecordId, setEditingRecordId] = useState<string | null>(null);

  return (
    <Popover>
      <PopoverTrigger className="inline-flex items-center justify-center rounded p-1 text-muted-foreground hover:text-foreground hover:bg-muted transition-colors">
        <MessageSquareText className="h-4 w-4" />
      </PopoverTrigger>
      <PopoverContent className="w-72">
        {editingRecordId ? (
          <MemoEditor
            record={records.find((r) => r.id === editingRecordId) ?? records[0]}
            onDone={() => setEditingRecordId(null)}
          />
        ) : (
          <div className="space-y-3">
            {records.map((record) => (
              <div key={record.id} className="space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium">メモ</span>
                  <button
                    type="button"
                    onClick={() => setEditingRecordId(record.id)}
                    className="inline-flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground"
                  >
                    <Pencil className="h-3 w-3" />
                    編集
                  </button>
                </div>
                {record.clockInMemo && (
                  <div>
                    <p className="text-xs text-muted-foreground">出勤</p>
                    <p className="text-sm whitespace-pre-wrap">{record.clockInMemo}</p>
                  </div>
                )}
                {record.clockOutMemo && (
                  <div>
                    <p className="text-xs text-muted-foreground">退勤</p>
                    <p className="text-sm whitespace-pre-wrap">{record.clockOutMemo}</p>
                  </div>
                )}
                {records.length > 1 && <hr className="border-muted" />}
              </div>
            ))}
          </div>
        )}
      </PopoverContent>
    </Popover>
  );
}
