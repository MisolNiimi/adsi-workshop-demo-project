"use client";

import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { type LeaveStatus, LEAVE_TYPE_LABELS } from "./leave-api";
import { useCancelLeave, useLeaves } from "./useLeaves";

const STATUS_LABELS: Record<LeaveStatus, string> = {
  PENDING: "申請中",
  APPROVED: "承認済",
  REJECTED: "却下",
  CANCELLED: "取消済",
};

const STATUS_VARIANTS: Record<LeaveStatus, "default" | "secondary" | "destructive" | "outline"> = {
  PENDING: "default",
  APPROVED: "secondary",
  REJECTED: "destructive",
  CANCELLED: "outline",
};

export function LeaveList() {
  const [statusFilter, setStatusFilter] = useState<LeaveStatus | "ALL">("ALL");
  const { data: leaves = [], isLoading } = useLeaves(
    statusFilter === "ALL" ? undefined : statusFilter,
  );
  const cancelMutation = useCancelLeave();

  if (isLoading) {
    return <p className="text-sm text-muted-foreground p-4">読み込み中...</p>;
  }

  if (leaves.length === 0) {
    return <p className="text-sm text-muted-foreground p-4">休暇申請はありません</p>;
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center gap-2">
        <Select
          value={statusFilter}
          onValueChange={(v) => setStatusFilter(v as LeaveStatus | "ALL")}
        >
          <SelectTrigger className="w-32">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全て</SelectItem>
            <SelectItem value="PENDING">申請中</SelectItem>
            <SelectItem value="APPROVED">承認済</SelectItem>
            <SelectItem value="REJECTED">却下</SelectItem>
            <SelectItem value="CANCELLED">取消済</SelectItem>
          </SelectContent>
        </Select>
      </div>

      <div className="border rounded-md">
        <table className="w-full text-sm">
          <thead className="bg-muted/50">
            <tr>
              <th className="text-left p-3">種別</th>
              <th className="text-left p-3">期間</th>
              <th className="text-left p-3">日数</th>
              <th className="text-left p-3">ステータス</th>
              <th className="text-left p-3">操作</th>
            </tr>
          </thead>
          <tbody>
            {leaves.map((leave) => (
              <tr key={leave.id} className="border-t">
                <td className="p-3">{LEAVE_TYPE_LABELS[leave.leaveType]}</td>
                <td className="p-3">
                  {leave.startDate === leave.endDate
                    ? leave.startDate
                    : `${leave.startDate} 〜 ${leave.endDate}`}
                </td>
                <td className="p-3">{leave.totalDays}日</td>
                <td className="p-3">
                  <Badge variant={STATUS_VARIANTS[leave.status]}>
                    {STATUS_LABELS[leave.status]}
                  </Badge>
                </td>
                <td className="p-3">
                  {leave.status === "APPROVED" && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        cancelMutation.mutate({ id: leave.id, version: leave.version })
                      }
                      disabled={cancelMutation.isPending}
                    >
                      取消
                    </Button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
