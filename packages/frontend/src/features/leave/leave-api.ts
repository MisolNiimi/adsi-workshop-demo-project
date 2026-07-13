import { apiClient } from "@/lib/api-client";

export type LeaveType = "ANNUAL_PAID" | "CONDOLENCE" | "SICK" | "REFRESH";
export type LeaveUnit = "FULL_DAY" | "AM_HALF" | "PM_HALF";
export type LeaveStatus = "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";

export const LEAVE_TYPE_LABELS: Record<LeaveType, string> = {
  ANNUAL_PAID: "年次有給休暇",
  CONDOLENCE: "慶弔休暇",
  SICK: "病気休暇",
  REFRESH: "リフレッシュ休暇",
};

export const LEAVE_UNIT_LABELS: Record<LeaveUnit, string> = {
  FULL_DAY: "全日",
  AM_HALF: "午前休",
  PM_HALF: "午後休",
};

export interface LeaveRequestDayDto {
  date: string;
  unit: LeaveUnit;
}

export interface LeaveCreateRequest {
  leaveType: LeaveType;
  startDate: string;
  endDate: string;
  days: LeaveRequestDayDto[];
  reason?: string;
}

export interface LeaveResponse {
  id: string;
  leaveType: LeaveType;
  leaveTypeName: string;
  startDate: string;
  endDate: string;
  days: LeaveRequestDayDto[];
  reason: string | null;
  status: LeaveStatus;
  requesterName: string;
  approverName: string | null;
  rejectReason: string | null;
  totalDays: number;
  version: number;
  createdAt: string;
}

export interface PendingLeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  leaveType: LeaveType;
  leaveTypeName: string;
  startDate: string;
  endDate: string;
  days: LeaveRequestDayDto[];
  reason: string | null;
  totalDays: number;
  version: number;
  createdAt: string;
}

export function createLeave(
  requesterId: string,
  request: LeaveCreateRequest,
): Promise<LeaveResponse> {
  return apiClient.post<LeaveResponse>(
    `/api/leaves?requesterId=${requesterId}`,
    request,
  );
}

export function fetchLeaves(
  requesterId: string,
  status?: LeaveStatus,
): Promise<LeaveResponse[]> {
  const params = new URLSearchParams({ requesterId });
  if (status) {
    params.set("status", status);
  }
  return apiClient.get<LeaveResponse[]>(`/api/leaves?${params.toString()}`);
}

export function fetchPendingLeaves(
  managerId: string,
): Promise<PendingLeaveResponse[]> {
  return apiClient.get<PendingLeaveResponse[]>(
    `/api/leaves/pending?managerId=${managerId}`,
  );
}

export function approveLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/approve?approverId=${approverId}`,
    { version },
  );
}

export function rejectLeave(
  id: string,
  approverId: string,
  reason: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/reject?approverId=${approverId}`,
    { reason, version },
  );
}

export function cancelLeave(
  id: string,
  requesterId: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/cancel?requesterId=${requesterId}`,
    { version },
  );
}
