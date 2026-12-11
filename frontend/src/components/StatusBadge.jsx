import React from 'react';

const labels = {
  PENDING: ['Chờ thanh toán', 'warning'],
  UNVERIFIED_TRANSFER: ['Chưa xác minh giao dịch', 'warning'],
  TRANSFER_REPORTED: ['Đã báo chuyển khoản – Chờ ghi nhận', 'info'],
  CASH_REPORTED: ['Đã đóng tại quầy', 'info'],
  COUNTER_COLLECTION: ['Chờ thanh toán', 'warning'],
  CHECKOUT_OPEN: ['Đang thanh toán', 'warning'],
  PAID_PENDING_ASSIGNMENT: ['Đã thanh toán – Chờ xếp lớp', 'info'],
  ENROLLED: ['Đã xếp lớp', 'success'],
  ASSIGNED: ['Đã xếp lớp', 'success'],
  STUDYING: ['Đang học', 'success'],
  ON_HOLD: ['Bảo lưu', 'hold'],
  PENDING_PAYMENT: ['Chưa thanh toán', 'warning'],
  FAILED: ['Chưa đạt', 'error'],
  OPEN: ['Đang mở', 'info'],
  CLOSED: ['Đã kết thúc', 'complete'],
  CANCELLED: ['Đã hủy', 'cancelled'],
  COMPLETED: ['Hoàn thành', 'complete'],
  REVIEW: ['Cần đối soát', 'warning'],
  REFUNDED: ['Đã hoàn tiền', 'info'],
  UNPAID: ['Chưa thanh toán', 'error'],
  PARTIAL: ['Đóng một phần', 'warning'],
  PAID: ['Đã thanh toán', 'success'],
  PRESENT: ['Có mặt', 'success'],
  ABSENT: ['Vắng không phép', 'error'],
  EXCUSED: ['Vắng có phép', 'warning'],
  LATE: ['Đi muộn', 'warning'],
  UNMARKED: ['Chưa điểm danh', 'info'],
  UPCOMING: ['Sắp tới', 'info'],
  IN_PROGRESS: ['Đang diễn ra', 'warning'],
  ENDED: ['Đã kết thúc', 'success'],
};

export const attendanceLabels = Object.fromEntries(
  ['PRESENT', 'ABSENT', 'EXCUSED', 'LATE'].map(status => [status, labels[status][0]]),
);

export function examStatus(exam, now = new Date(exam.businessNow || Date.now())) {
  const start = new Date(exam.starts_at.replace(' ', 'T'));
  const end = new Date(exam.ends_at.replace(' ', 'T'));
  if (now < start) return 'UPCOMING';
  return now < end ? 'IN_PROGRESS' : 'ENDED';
}

export default function StatusBadge({ status }) {
  const [label, tone] = labels[status] ?? ['Chưa xác định', 'info'];
  return <span className={'status-badge status-' + tone}>{label}</span>;
}
