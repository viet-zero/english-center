import { useEffect, useRef, useState } from 'react';
import { api } from '../services/api.js';

export default function useRegistrationSchedule({ courseId, studentId, shift, days, staff = false, enabled, onError }) {
  const key = enabled && courseId && shift && days.length && (!staff || studentId)
    ? JSON.stringify([courseId, studentId ?? null, shift, [...days].sort((a, b) => a - b)]) : null;
  const [result, setResult] = useState(null);
  const [revision, setRevision] = useState(0);
  const errorHandler = useRef(onError);
  errorHandler.current = onError;
  useEffect(() => {
    if (!key) return;
    const controller = new AbortController();
    setResult(null);
    const timeout = setTimeout(() => {
      setResult({ key, conflicts: [], error: 'Kiểm tra lịch học quá lâu. Hãy thử lại trước khi đăng ký.' });
      controller.abort();
    }, 10000);
    const [courseId, studentId, preferredShift, preferredDays] = JSON.parse(key);
    const task = staff
      ? api.staffScheduleCheck({ studentId, courseId, preferredShift, preferredDays }, controller.signal)
      : api.courseScheduleCheck(courseId, preferredShift, preferredDays, controller.signal);
    task.then(check => {
      if (!Array.isArray(check?.conflicts)) throw new Error('Invalid schedule response');
      if (!controller.signal.aborted) setResult({ key, conflicts: check.conflicts, error: '' });
    }).catch(error => {
      if (controller.signal.aborted) return;
      setResult({ key, conflicts: [], error: 'Không kiểm tra được lịch học. Hãy thử lại trước khi đăng ký.' });
      if (error.status === 401) errorHandler.current?.(error);
    }).finally(() => clearTimeout(timeout));
    return () => { clearTimeout(timeout); controller.abort(); };
  }, [key, staff, revision]);
  const current = result?.key === key ? result : null;
  return {
    checking: Boolean(key && !current),
    conflicts: current?.conflicts ?? [],
    error: current?.error ?? '',
    blocked: Boolean(key && (!current || current.error || current.conflicts.length)),
    update: check => setResult({ key, conflicts: check.conflicts, error: '' }),
    retry: () => { setResult(null); setRevision(value => value + 1); },
  };
}
