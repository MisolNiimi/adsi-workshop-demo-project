"use client";

import { MessageSquareText, Pencil } from "lucide-react";
import { useState } from "react";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import type { AttendanceRecordResponse } from "./attendance-api";
import { useUpdateMemo } from "./useAttendance";

interface MemoPopoverProps {
  record: AttendanceRecordResponse;
}

export function MemoPopover({ record }: MemoPopoverProps) {
  const hasMemo = !!record.clockInMemo || !!record.clockOutMemo;
  const [editing, setEditing] = useState(false);
  const [clockInMemo, setClockInMemo] = useState(record.clockInMemo ?? "");
  const [clockOutMemo, setClockOutMemo] = useState(record.clockOutMemo ?? "");
  const updateMemoMutation = useUpdateMemo();

  if (!hasMemo && !editing) {
    return null;
  }

  const handleSave = () => {
    updateMemoMutation.mutate(
      {
        recordId: record.id,
        request: { clockInMemo: clockInMemo || null, clockOutMemo: clockOutMemo || null },
      },
      { onSuccess: () => setEditing(false) },
    );
  };

  return (
    <Popover>
      <PopoverTrigger className="inline-flex items-center justify-center rounded p-1 text-muted-foreground hover:text-foreground hover:bg-muted transition-colors">
        <MessageSquareText className="h-4 w-4" />
      </PopoverTrigger>
      <PopoverContent className="w-72">
        {!editing ? (
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium">メモ</span>
              <button
                type="button"
                onClick={() => setEditing(true)}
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
          </div>
        ) : (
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
                onClick={() => setEditing(false)}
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
        )}
      </PopoverContent>
    </Popover>
  );
}
