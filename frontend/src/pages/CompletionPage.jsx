import React, { useEffect, useState } from 'react';
import { api } from '../services/api.js';
import ActionDialog from '../components/ActionDialog.jsx';
import PaginatedTable from '../components/PaginatedTable.jsx';

const decisions = { PASS: 'Đạt', FAIL: 'Chưa đạt điểm', FINANCIAL_HOLD: 'Chờ hoàn tất học phí' };

export default function CompletionPage({ scope, onError }) {
  const [course, setCourse] = useState(null);
  const [classes, setClasses] = useState([]);
  const [classId, setClassId] = useState('');
  const [view, setView] = useState(null);
  const [results, setResults] = useState([]);
  const [certificates, setCertificates] = useState([]);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        if (scope === 'student') {
          const [rows, documents] = await Promise.all([api.completionResults(), api.certificates()]);
          if (active) { setResults(rows); setCertificates(documents); }
        } else {
          const list = await api.completionClasses(scope);
          if (active) setClasses(list);
        }
      } catch (error) { if (active) onError(error); }
    }
    load();
    return () => { active = false; };
  }, [scope, onError]);

  async function run(action, confirmation) {
    setBusy(true);
    setMessage('');
    onError(null);
    try { await action(); setMessage(confirmation); }
    catch (error) { onError(error); }
    finally { setBusy(false); }
  }

  if (scope === 'student') return <section className="panel">
    <h1>Kết quả và chứng chỉ</h1>
    <PaginatedTable label="Kết quả cuối khóa" rows={results} rowKey={item => item.classCode}
      empty="Chưa có kết quả đã chốt." columns={[
        { label: 'Lớp', render: item => item.classCode },
        { label: 'Khóa học', render: item => item.moduleName },
        { label: 'Điểm', render: item => item.finalScore + '/10' },
        { label: 'Kết quả', render: item => decisions[item.decision] },
      ]} />
    <h2>Chứng chỉ khóa học</h2>
    <p>Chứng chỉ được cấp khi đạt điểm các học phần và hoàn tất học phí của khóa.</p>
    <PaginatedTable label="Chứng chỉ khóa học" rows={certificates} rowKey={item => item.id}
      empty="Chưa có chứng chỉ được cấp." columns={[
        { label: 'Mã chứng chỉ', render: item => item.code },
        { label: 'Khóa học', render: item => item.courseName },
        { label: 'Điểm', render: item => item.finalScore + '/10' },
        { label: 'Thao tác', render: item => <a href={'/api/academics/student/certificates/' + encodeURIComponent(item.id) + '/pdf'}>Tải PDF {item.code}</a> },
      ]} />
  </section>;

  const finalized = Boolean(view?.classroom.finalized_at);
  const canFinalize = !finalized && view?.ended && view.students.length > 0 && view.students.every(item => item.ready);
  return <section className="panel">
    <h1>{scope === 'training' ? 'Chốt kết quả cuối khóa' : 'Điểm tổng kết lớp giảng dạy'}</h1>
    {course && <button className="secondary" onClick={() => setCourse(null)}>Tất cả khóa học</button>}
    <div className="course-gallery detail-section">
      {course ? (classes.filter(item => item.courseId === course).map(item =>
        <button key={item.id} className="outline" disabled={busy} onClick={() => {
          setClassId(item.id);
          setView(null);
          run(async () => setView(await api.completionClass(scope, item.id)), '');
        }}><code>{item.classCode}</code> · {item.courseName}</button>)) :
        [...Map.groupBy(classes, item => item.courseId)].map(([id, rows]) =>
          <button key={id} className="outline" onClick={() => setCourse(id)}>
            {rows[0].courseName} · {rows.length} lớp
          </button>)}
    </div>
    {!classes.length && <p>Chưa có lớp để xem kết quả.</p>}
    {message && <p role="status">{message}</p>}
    {view && <ActionDialog title="Kết quả lớp" busy={busy} onClose={() => setView(null)}>
      <p>Điểm bài thi của trung tâm dùng thang 0–10, kể cả khóa luyện thi chứng chỉ quốc tế.</p>
      <p>Điểm tổng kết = (điểm thi thử + điểm thi cuối khóa) ÷ 2. Nếu có nhiều bài cùng loại, dùng điểm trung bình của loại đó.</p>
      <p>{finalized ? "Ngưỡng đạt đã lưu " + view.classroom.completion_pass_score : "Ngưỡng đạt 5"}/10</p>
      <p>{finalized ? 'Đã chốt điểm.' :
        view.ended ? 'Lịch học và kỳ thi đã kết thúc.' : 'Lớp chưa kết thúc đầy đủ lịch học và kỳ thi.'}</p>
      {!finalized && !['MOCK', 'FINAL'].every(kind => view.exams.some(exam => exam.kind === kind)) &&
        <p role="alert">Cần có kỳ thi mang tên bắt đầu bằng “Thi thử” và “Thi cuối khóa” để chốt điểm.</p>}
      <PaginatedTable key={classId} label="Kết quả học viên" rows={view.students} rowKey={item => item.enrollmentId}
        empty="Lớp chưa có học viên." columns={[
          { label: 'Học viên', render: item => item.fullName },
          { label: 'Điểm', render: item => item.finalScore == null ? 'Chưa đủ điểm' : item.finalScore + '/10' },
          { label: 'Học phí', render: item => item.paid ? 'Đã đủ' : 'Chưa hoàn tất' },
          { label: 'Số điểm còn thiếu', render: item => item.missingGrades || '—' },
          { label: 'Kết quả', render: item => decisions[item.decision] ?? '—' },
          ...(scope === 'training' && finalized ? [{
            label: 'Thao tác',
            render: item => item.decision === 'FAIL' ? '—' : <button type="button" className="outline"
              aria-label={'Kiểm tra và cấp chứng chỉ cho ' + item.fullName} disabled={busy} onClick={() => run(async () => {
                await api.issueCertificate(classId, item.enrollmentId);
                setView(await api.completionClass(scope, classId));
              }, 'Đã kiểm tra học phí và kết quả.')}>Cấp chứng chỉ</button>,
          }] : []),
        ]} />
      {scope === 'training' && !finalized && <button disabled={busy || !canFinalize} onClick={() => run(async () => {
        await api.finalizeClass(classId);
        setView(await api.completionClass(scope, classId));
      }, 'Đã chốt kết quả và cấp chứng chỉ cho học viên đủ điều kiện.')}>Chốt kết quả lớp</button>}
    </ActionDialog>}
  </section>;
}
