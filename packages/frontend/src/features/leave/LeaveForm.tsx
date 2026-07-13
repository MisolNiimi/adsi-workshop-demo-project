"use client";

import { useState, useMemo } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import {
  type LeaveType,
  type LeaveUnit,
  type LeaveRequestDayDto,
  LEAVE_TYPE_LABELS,
  LEAVE_UNIT_LABELS,
} from "./leave-api";
import { useCreateLeave } from "./useLeaves";

function getDatesBetween(start: string, end: string): string[] {
  const dates: string[] = [];
  const current = new Date(start);
  const endDate = new Date(end);
  while (current <= endDate) {
    dates.push(current.toISOString().split("T")[0]);
    current.setDate(current.getDate() + 1);
  }
  return dates;
}

interface LeaveFormProps {
  onSuccess?: () => void;
}

export function LeaveForm({ onSuccess }: LeaveFormProps) {
  const [leaveType, setLeaveType] = useState<LeaveType>("ANNUAL_PAID");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [reason, setReason] = useState("");
  const [dayUnits, setDayUnits] = useState<Record<string, LeaveUnit>>({});

  const createMutation = useCreateLeave();

  const dates = useMemo(() => {
    if (!startDate || !endDate || endDate < startDate) return [];
    return getDatesBetween(startDate, endDate);
  }, [startDate, endDate]);

  const totalDays = useMemo(() => {
    return dates.reduce((sum, date) => {
      const unit = dayUnits[date] ?? "FULL_DAY";
      return sum + (unit === "FULL_DAY" ? 1 : 0.5);
    }, 0);
  }, [dates, dayUnits]);

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!startDate || !endDate || dates.length === 0) return;

    const days: LeaveRequestDayDto[] = dates.map((date) => ({
      date,
      unit: dayUnits[date] ?? "FULL_DAY",
    }));

    createMutation.mutate(
      { leaveType, startDate, endDate, days, reason: reason || undefined },
      { onSuccess },
    );
  }

  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  const minDate = tomorrow.toISOString().split("T")[0];

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <div className="space-y-2">
        <Label>休暇種別</Label>
        <Select value={leaveType} onValueChange={(v) => setLeaveType(v as LeaveType)}>
          <SelectTrigger>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {Object.entries(LEAVE_TYPE_LABELS).map(([value, label]) => (
              <SelectItem key={value} value={value}>
                {label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <div className="grid grid-cols-2 gap-4">
        <div className="space-y-2">
          <Label>開始日</Label>
          <Input
            type="date"
            min={minDate}
            value={startDate}
            onChange={(e) => {
              setStartDate(e.target.value);
              if (!endDate || e.target.value > endDate) {
                setEndDate(e.target.value);
              }
            }}
          />
        </div>
        <div className="space-y-2">
          <Label>終了日</Label>
          <Input
            type="date"
            min={startDate || minDate}
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
          />
        </div>
      </div>

      {dates.length > 0 && (
        <div className="space-y-2">
          <Label>日別設定</Label>
          <div className="border rounded-md p-3 space-y-2 max-h-48 overflow-y-auto">
            {dates.map((date) => (
              <div key={date} className="flex items-center justify-between">
                <span className="text-sm">{date}</span>
                <Select
                  value={dayUnits[date] ?? "FULL_DAY"}
                  onValueChange={(v) =>
                    setDayUnits((prev) => ({ ...prev, [date]: v as LeaveUnit }))
                  }
                >
                  <SelectTrigger className="w-28">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {Object.entries(LEAVE_UNIT_LABELS).map(([value, label]) => (
                      <SelectItem key={value} value={value}>
                        {label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            ))}
          </div>
          <p className="text-sm text-muted-foreground">合計: {totalDays} 日</p>
        </div>
      )}

      <div className="space-y-2">
        <Label>理由（任意）</Label>
        <textarea
          className="flex min-h-[60px] w-full rounded-md border border-input bg-background px-3 py-2 text-sm placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
          value={reason}
          onChange={(e: React.ChangeEvent<HTMLTextAreaElement>) => setReason(e.target.value)}
          placeholder="理由を入力..."
          rows={2}
        />
      </div>

      <div className="flex justify-end gap-2">
        <Button type="submit" disabled={createMutation.isPending || dates.length === 0}>
          {createMutation.isPending ? "送信中..." : "申請する"}
        </Button>
      </div>
    </form>
  );
}
