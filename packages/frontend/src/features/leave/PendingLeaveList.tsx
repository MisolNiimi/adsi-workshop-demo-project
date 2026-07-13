"use client";

import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogFooter,
} from "@/components/ui/dialog";
import { LEAVE_TYPE_LABELS, LEAVE_UNIT_LABELS } from "./leave-api";
import { useApproveLeave, usePendingLeaves, useRejectLeave } from "./useLeaves";

export function PendingLeaveList() {
  const { data: pendingLeaves = [], isLoading } = usePendingLeaves();
  const approveMutation = useApproveLeave();
  const rejectMutation = useRejectLeave();
  const [rejectTarget, setRejectTarget] = useState<{ id: string; version: number } | null>(null);
  const [rejectReason, setRejectReason] = useState("");

  if (isLoading) {
    return <p className="text-sm text-muted-foreground p-4">読み込み中...</p>;
  }

  if (pendingLeaves.length === 0) {
    return null;
  }

  return (
    <>
      <div className="space-y-3">
        {pendingLeaves.map((leave) => (
          <div key={leave.id} className="border rounded-md p-4 space-y-2">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Badge variant="outline">休暇</Badge>
                <span className="font-medium text-sm">{leave.requesterName}</span>
              </div>
              <span className="text-xs text-muted-foreground">
                {new Date(leave.createdAt).toLocaleDateString("ja-JP")}
              </span>
            </div>
            <div className="text-sm space-y-1">
              <p>
                {LEAVE_TYPE_LABELS[leave.leaveType]} /{" "}
                {leave.startDate === leave.endDate
                  ? leave.startDate
                  : `${leave.startDate} 〜 ${leave.endDate}`}
                {" "}({leave.totalDays}日)
              </p>
              {leave.days.length > 1 && (
                <p className="text-xs text-muted-foreground">
                  {leave.days.map((d) => `${d.date}(${LEAVE_UNIT_LABELS[d.unit]})`).join(", ")}
                </p>
              )}
              {leave.reason && (
                <p className="text-muted-foreground">理由: {leave.reason}</p>
              )}
            </div>
            <div className="flex gap-2 pt-1">
              <Button
                size="sm"
                onClick={() =>
                  approveMutation.mutate({ id: leave.id, version: leave.version })
                }
                disabled={approveMutation.isPending}
              >
                承認
              </Button>
              <Button
                size="sm"
                variant="destructive"
                onClick={() => setRejectTarget({ id: leave.id, version: leave.version })}
              >
                却下
              </Button>
            </div>
          </div>
        ))}
      </div>

      <Dialog open={!!rejectTarget} onOpenChange={() => setRejectTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>却下理由</DialogTitle>
          </DialogHeader>
          <Input
            placeholder="却下理由を入力..."
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
          />
          <DialogFooter>
            <Button variant="ghost" onClick={() => setRejectTarget(null)}>
              キャンセル
            </Button>
            <Button
              variant="destructive"
              disabled={!rejectReason.trim() || rejectMutation.isPending}
              onClick={() => {
                if (rejectTarget) {
                  rejectMutation.mutate(
                    { id: rejectTarget.id, reason: rejectReason, version: rejectTarget.version },
                    {
                      onSuccess: () => {
                        setRejectTarget(null);
                        setRejectReason("");
                      },
                    },
                  );
                }
              }}
            >
              却下する
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}
