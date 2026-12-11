export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export async function request(path, options) {
  const response = await fetch('/api' + path, {
    credentials: 'same-origin',
    cache: 'no-store',
    ...options,
  });
  if (!response.ok) {
    const messages = {
      400: 'Dữ liệu gửi lên chưa hợp lệ.',
      401: 'Phiên đăng nhập đã hết hạn hoặc thông tin đăng nhập không đúng.',
      403: 'Bạn không có quyền thực hiện thao tác này.',
      404: 'Không tìm thấy dữ liệu.',
      409: 'Dữ liệu đã thay đổi hoặc không đáp ứng điều kiện xử lý.',
    };
    const problem = await response.json().catch(() => null);
    const examInputError = response.status === 400 && (path.startsWith('/admin/demo') || path.startsWith('/training/exams') || /^\/training\/courses\/[^/]+\/scheduled-classes$/.test(path)) &&
      problem?.detail !== 'Invalid request data';
    const message = ([409, 503].includes(response.status) || examInputError) && problem?.detail
      ? problem.detail
      : messages[response.status] ?? 'Máy chủ chưa xử lý được yêu cầu.';
    throw new ApiError(response.status, message);
  }
  return response.status === 204 ? undefined : response.json();
}

let lastCsrf;

async function post(path, body, contentType, method = 'POST', signal) {
  const csrf = await request('/auth/csrf', { signal });
  lastCsrf = csrf;
  const headers = { [csrf.headerName]: csrf.token };
  if (contentType) headers['Content-Type'] = contentType;
  return request(path, { method, headers, body, signal });
}

const id = encodeURIComponent;
export const json = (path, data, method, signal) => post(path, JSON.stringify(data), 'application/json', method, signal);

export const api = {
  courseClasses: courseId => request('/catalog/courses/' + id(courseId) + '/classes'),
  classRoster: classId => request('/training/classes/' + id(classId) + '/roster'),
  managementClasses: (courseId, signal) => request('/admin/catalog/courses/' + id(courseId) + '/classes', { signal }),
  managementSchedule: (classId, signal) => request('/admin/catalog/classes/' + id(classId) + '/schedule', { signal }),
  managedCourseClasses: (courseId, signal) => request('/training/courses/' + id(courseId) + '/classes', { signal }),
  createScheduledCourseClass: (courseId, data) => json('/training/courses/' + id(courseId) + '/scheduled-classes', data, 'POST', AbortSignal.timeout(30000)),
  workSchedule: (scope, day, signal) => request((scope === 'admin' ? '/admin' : '/training') + '/work-schedule?day=' + id(day), { signal }),
  workEmployees: () => request('/admin/work-schedule/employees'),
  createWorkShift: body => json('/admin/work-schedule', body),
  openCounter: (classId, preferredShift) => json('/enrollments/counter', { classId, preferredShift }),
  courseScheduleCheck: (courseId, preferredShift, preferredDays) =>
    json('/enrollments/course-schedule-check', { courseId, preferredShift, preferredDays }),
  openCourseCounter: (courseId, preferredShift, preferredDays, couponCode, acceptedCourses) => json('/enrollments/course-counter',
    { courseId, preferredShift, preferredDays, acceptedCourses, couponCode: couponCode?.trim() || undefined }),
  openCourseCheckout: (courseId, couponCode, preferredShift, preferredDays, acceptedCourses) => json('/enrollments/course-checkout',
    { courseId, couponCode: couponCode?.trim() || undefined, preferredShift, preferredDays, acceptedCourses }),
  reportStaffTransfer: code => json('/training/registrations/counter/' + id(code) + '/report-transfer', {}),
  staffCounterStatus: (code, signal) => request('/training/registrations/counter/' + id(code), { signal }),
  staffCounter: body => json('/training/registrations/counter', body),
  staffSearch: (q, signal) => request('/staff/search?q=' + id(q), { signal }),
  staffStudents: (q, signal) => request('/staff/students?q=' + id(q), { signal }),
  trainingStudentRegistrations: (studentId, signal) => request('/training/registrations/student?' +
    new URLSearchParams({ studentId }), { signal }),
  staffPaidCourses: (studentId, page, signal) => request('/training/registrations/paid-courses?' +
    new URLSearchParams({ studentId, page }), { signal }),
  staffRegistrations: (studentId, page, signal, courseId, includeAssigned = false) => request('/training/registrations?' +
    new URLSearchParams({ page, ...(studentId && { studentId }), ...(courseId && { courseId }), ...(includeAssigned && { includeAssigned }) }), { signal }),
  assignmentClasses: registration => request('/training/registrations/' + id(registration) + '/classes'),
  placementShiftSummary: courseId => request('/training/registrations/shift-summary?courseId=' + id(courseId)),
  placementOverview: signal => request('/training/registrations/placement-overview', { signal }),
  updatePlacementPreference: (registration, body) => json('/training/registrations/' + id(registration) + '/placement-preference', body, 'PUT'),
  placementExclusions: (courseId, classId, signal) => request('/training/registrations/placement-exclusions?' +
    new URLSearchParams({ courseId, classId }), { signal }),
  placementHistory: (classId, beforeId, signal) => request('/training/registrations/placement-history?'
    + new URLSearchParams(beforeId == null ? { classId } : { classId, beforeId }), { signal }),
  placementRoster: (classId, signal) => request('/training/registrations/placement-roster?' + new URLSearchParams({ classId }), { signal }),
  placementQueue: (courseId, classId, signal) => request('/training/registrations/placement-queue?' +
    new URLSearchParams({ courseId, ...(classId && { classId }) }), { signal }),
  placementCounts: signal => request('/training/registrations/counts', { signal }),
  assignClassBatch: (targetClassId, items) => json('/training/registrations/assign-batch', { targetClassId, items }),
  unassignClass: (registration, expectedClassId) => json('/training/registrations/' + id(registration) + '/unassign', { expectedClassId }),
  assignClass: (registration, expectedClassId, targetClassId) => json(
    '/training/registrations/' + id(registration) + '/assign', { expectedClassId, targetClassId }),
  coupons: () => request('/admin/discounts'),
  enrollmentCoupons: (courseId, signal) => request('/enrollments/eligible-discounts?' + new URLSearchParams({ courseId }), { signal }),
  trainingCoupons: (studentId, courseId, signal) => request('/training/registrations/eligible-discounts?' +
    new URLSearchParams({ studentId, courseId }), { signal }),
  createCoupon: data => json('/admin/discounts', data),
  updateCoupon: (couponId, data) => json('/admin/discounts/' + id(couponId), data, 'PUT'),
  confirmFree: code => json('/enrollments/checkout/' + id(code) + '/confirm-free', {}),
  forgotPassword: phone => json('/auth/password/forgot', { phone }),
  resetPassword: data => json('/auth/password/reset', data),
  tuitionSummary: signal => request('/enrollments/tuition-summary', { signal }),
  searchAccountingInvoices: (q, page, signal, filters = {}) =>
    request('/accounting/invoices/search?' + new URLSearchParams({ q, page, ...filters }), { signal }),
  searchInvoiceClasses: (q, signal) => request('/accounting/invoices/classes?' + new URLSearchParams({ q }), { signal }),
  classInvoices: (classId, signal) => request('/accounting/invoices/classes/' + id(classId), { signal }),
  accountingInvoice: (code, signal) => request('/accounting/invoices/lookup?code=' + encodeURIComponent(code), { signal }),
  yearlyCollections: (year, page) => request('/accounting/tuition/yearly-summary?year=' + id(year) + '&page=' + id(page)),
  revenue: (from, to) => request('/accounting/revenue?from=' + id(from) + '&to=' + id(to)),
  revenueTransactions: (from, to, q, page) => request('/accounting/revenue/transactions?' +
    new URLSearchParams({ from, to, q, page })),
  revenueInvoice: invoiceId => request('/accounting/revenue/invoices/' + id(invoiceId)),
  completionTestMode: () => request('/admin/completion-test-mode'),
  setCompletionTestMode: enabled => json('/admin/completion-test-mode', { enabled }, 'PUT'),
  completionClasses: scope => request((scope === 'training' ? '/training' : '/academics/teacher') + '/completion/classes'),
  completionClass: (scope, classId) => request((scope === 'training' ? '/training' : '/academics/teacher') + '/completion/classes/' + id(classId)),
  completionPolicy: (classId, data) => json('/training/completion/classes/' + id(classId) + '/policy', data, 'PUT'),
  finalizeClass: classId => json('/training/completion/classes/' + id(classId) + '/finalize', {}),
  issueCertificate: (classId, enrollmentId) => json('/training/completion/classes/' + id(classId) + '/certificates/' + id(enrollmentId), {}),
  completionResults: () => request('/academics/student/completion'),
  studentClassHistory: signal => request('/academics/student/class-history', { signal }),
  certificates: () => request('/academics/student/certificates'),
  studentRequests: () => request('/academics/student/requests'),
  requestEnrollments: () => request('/academics/student/request-enrollments'),
  studentTransferClasses: enrollmentId => request('/academics/student/request-enrollments/' + id(enrollmentId) + '/classes'),
  retentionCredits: () => request('/academics/student/retention-credits'),
  resumeCourses: retentionId => request('/academics/student/retention-credits/' + id(retentionId) + '/courses'),
  submitResumeRequest: data => json('/academics/student/resume-requests', data),
  submitStudentRequest: data => json('/academics/student/requests', data),
  trainingRequests: () => request('/training/student-requests'),
  resumeClasses: requestId => request('/training/student-requests/' + id(requestId) + '/classes'),
  reviewStudentRequest: (requestId, data) => json('/training/student-requests/' + id(requestId), data, 'PUT'),
  retentionAccounting: () => request('/accounting/retention-credits'),
  studentRefunds: () => request('/payments/student-refunds'),
  refundStudentRequest: (requestId, data) => json('/payments/student-refunds/' + id(requestId), data),
  accounts: () => request('/admin/accounts'),
  updateAccount: (accountId, data) => json('/admin/accounts/' + id(accountId), data, 'PUT'),
  changePassword: data => json('/auth/password', data, 'PUT'),
  learningContent: (scope, classId) => request('/academics/' + scope + '/classes/' + id(classId) + '/content'),
  publishLearningContent: (classId, data) => json('/academics/teacher/classes/' + id(classId) + '/content', data),
  submitAssignment: (classId, assignmentId, answer) => json(
    '/academics/student/classes/' + id(classId) + '/assignments/' + id(assignmentId) + '/submission',
    { answer }, 'PUT'),
  academicClasses: (scope, signal) => request('/academics/' + scope + '/classes', { signal }),
  academicClass: (scope, classId) => request('/academics/' + scope + '/classes/' + id(classId)),
  createExam: (classId, exam) => json('/academics/teacher/classes/' + id(classId) + '/exams', exam),
  updateTeacherExam: (classId, examId, exam) => json('/academics/teacher/classes/' + id(classId) + '/exams/' + id(examId), exam, 'PUT'),
  attendanceRoster: (classId, lessonId) => request('/academics/teacher/classes/' + id(classId) + '/lessons/' + id(lessonId) + '/attendance'),
  saveAttendance: (classId, lessonId, statuses) => json(
    '/academics/teacher/classes/' + id(classId) + '/lessons/' + id(lessonId) + '/attendance', { statuses }, 'PUT'),
  attendance: (classId, lessonId, enrollmentId, status) => json(
    '/academics/teacher/classes/' + id(classId) + '/lessons/' + id(lessonId) + '/attendance/' + id(enrollmentId),
    { status }, 'PUT'),
  grade: (classId, examId, enrollmentId, score) => json(
    '/academics/teacher/classes/' + id(classId) + '/exams/' + id(examId) + '/grades/' + id(enrollmentId),
    typeof score === 'object' ? score : { score }, 'PUT'),
  timetable: (scope, start) => request((scope === 'training' ? '/training' : '/academics/' + scope)
    + '/timetable?start=' + id(start)),
  quickCreateStudent: data => json('/v1/students/quick-create', data),
  registrationClasses: (courseId, signal, includeFull = false) => request('/training/registrations/open-classes?' + new URLSearchParams({ courseId, includeFull }), { signal }),
  createStudent: data => json('/users/students', data),
  createEmployee: data => json('/users/employees', data),
  roomCatalog: signal => request('/training/room-scheduling/room-catalog', { signal }),
  createRoom: body => json('/training/room-scheduling/room-catalog', body),
  deleteRoom: roomId => json('/training/room-scheduling/room-catalog/' + id(roomId), {}, 'DELETE'),
  schedulingClasses: () => request('/training/room-scheduling/classes'),
  vacantRooms: (filters, signal) => request('/training/room-scheduling/vacant-rooms?' + new URLSearchParams(filters), { signal }),
  teacherRoster: classId => request('/academics/teacher/timetable/' + id(classId) + '/roster'),
  schedulingRooms: (day, shift) => request('/training/room-scheduling/rooms?day=' + id(day) + '&shift=' + id(shift)),
  roomSessionOptions: (filters, signal) => request('/training/room-scheduling/sessions?' + new URLSearchParams(filters), { signal }),
  scheduleRoomSessions: data => json('/training/room-scheduling/sessions', data),
  scheduleRoom: data => json('/training/room-scheduling', data),
  trainingExams: () => request('/training/exams'),
  examOptions: () => request('/training/exams/options'),
  updateJointExam: body => json('/training/exams/joint', body, 'PUT'),
  createJointExam: body => json('/training/exams/joint', body),
  invigilators: (teachersOnly = false, signal) => request('/training/exams/invigilators' + (teachersOnly ? '?teachersOnly=true' : ''), { signal }),
  updateExam: (examId, data) => json('/training/exams/' + id(examId), data, 'PUT'),
  updateCourse: (courseId, data) => json('/training/courses/' + id(courseId), data, 'PUT'),
  updateModule: (moduleId, data) => json('/training/modules/' + id(moduleId), data, 'PUT'),
  updateClass: (classId, data) => json('/training/classes/' + id(classId), data, 'PUT'),
  createCourse: data => json('/training/courses', data),
  createModule: (courseId, data) => json('/training/courses/' + id(courseId) + '/modules', data),
  trainingCourses: signal => request('/training/courses', { signal }),
  trainingModules: courseId => request('/training/courses/' + id(courseId) + '/modules'),
  trainingClasses: moduleId => request('/training/modules/' + id(moduleId) + '/classes'),
  notifications: (page = 1, size = 8, signal) => request('/notifications?' + new URLSearchParams({ page, size }), { signal }),
  markNotificationRead: notificationId => json('/notifications/' + id(notificationId) + '/read', {}, 'PUT'),
  markAllNotificationsRead: () => json('/notifications/read-all', {}, 'PUT'),
  workQueueCounts: (role, signal) => request('/work-queue/counts?' + new URLSearchParams({ role }), { signal }),
  me: () => request('/auth/me'),
  async login(username, password) {
    await post('/auth/login', new URLSearchParams({ username, password }),
      'application/x-www-form-urlencoded');
    return request('/auth/me');
  },
  logout: () => post('/auth/logout'),
  courses: () => request('/catalog/courses'),
  modules: courseId => request('/catalog/courses/' + id(courseId) + '/modules'),
  classes: moduleId => request('/catalog/modules/' + id(moduleId) + '/classes'),
  paymentMode: () => request('/enrollments/payment-mode'),
  demoPayment: code => json('/enrollments/checkout/' + id(code) + '/demo-payment', {}),
  openCheckout: (classId, couponCode, preferredShift, preferredDays) => json('/enrollments/checkout',
    { classId, couponCode: couponCode?.trim() || undefined, preferredShift, preferredDays }),
  checkoutStatus: (orderCode, signal) => request('/enrollments/checkout/' + id(orderCode), { signal }),
  studentOrders: page => request('/enrollments?page=' + id(page)),
  registeredCourses: () => request('/enrollments/registered-courses'),
  browseOrders: (filters, signal) => request('/enrollments/orders?' + new URLSearchParams(
    Object.entries(filters).filter(([, value]) => value !== ''),
  ), { signal }),
  cancelCheckout: code => json('/enrollments/checkout/' + id(code) + '/cancel', {}),
  reportTransfer: code => json('/enrollments/checkout/' + id(code) + '/report-transfer', {}),
  abandonCheckout: code => {
    if (!lastCsrf) return Promise.resolve();
    return request('/enrollments/checkout/' + id(code) + '/cancel', {
      method: 'POST', keepalive: true, headers: { [lastCsrf.headerName]: lastCsrf.token },
    });
  },
  reviewClasses: reference => request('/payments/reviews/' + id(reference) + '/classes'),
  resolveReview: (reference, data) => json('/payments/reviews/' + id(reference) + '/resolve', data),
  unmatchedPayments: () => request('/payments/sepay/unmatched'),
  paymentReviews: () => request('/payments/reviews'),
  invoice: invoiceId => request('/invoices/' + id(invoiceId)),
  pay: (invoiceId, payment) => json('/invoices/' + id(invoiceId) + '/payments', payment),
};
