"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { CorrectionList } from "@/features/correction/CorrectionList";
import { LeaveForm } from "@/features/leave/LeaveForm";
import { LeaveList } from "@/features/leave/LeaveList";
import { cn } from "@/lib/utils";

type Tab = "correction" | "leave";

export default function CorrectionsPage() {
  const [tab, setTab] = useState<Tab>("correction");
  const [showLeaveForm, setShowLeaveForm] = useState(false);

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">申請管理</h1>

      <div className="flex border-b">
        <button
          type="button"
          className={cn(
            "px-4 py-2 text-sm font-medium border-b-2 -mb-px transition-colors",
            tab === "correction"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground",
          )}
          onClick={() => setTab("correction")}
        >
          勤怠修正
        </button>
        <button
          type="button"
          className={cn(
            "px-4 py-2 text-sm font-medium border-b-2 -mb-px transition-colors",
            tab === "leave"
              ? "border-primary text-primary"
              : "border-transparent text-muted-foreground hover:text-foreground",
          )}
          onClick={() => setTab("leave")}
        >
          休暇申請
        </button>
      </div>

      {tab === "correction" && <CorrectionList />}

      {tab === "leave" && (
        <div className="space-y-4">
          <div className="flex justify-end">
            <Button onClick={() => setShowLeaveForm(true)}>新規申請</Button>
          </div>
          <LeaveList />
        </div>
      )}

      <Dialog open={showLeaveForm} onOpenChange={setShowLeaveForm}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>休暇申請</DialogTitle>
          </DialogHeader>
          <LeaveForm onSuccess={() => setShowLeaveForm(false)} />
        </DialogContent>
      </Dialog>
    </div>
  );
}
