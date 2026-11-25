import React, { useEffect, useState } from 'react';
import PaginatedTable from '../components/PaginatedTable.jsx';
import useRevealEditor from '../components/useRevealEditor.js';
import { api } from '../services/api.js';

export default function LearningContent({ classId, teacher, onError }) {
  const scope = teacher ? 'teacher' : 'student';
  const [data, setData] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [assignment, setAssignment] = useState(null);
  const assignmentHeading = useRevealEditor(assignment);

  useEffect(() => {
    let active = true;
    api.learningContent(scope, classId).then(result => {
      if (active) setData(result);
    }).catch(error => { if (active) onError(error); });
    return () => { active = false; };
  }, [classId, scope, onError]);

  function submit(action, confirmation) {
    return async event => {
      event.preventDefault();
      const form = event.currentTarget;
      const values = Object.fromEntries(new FormData(form));
      setBusy(true);
      setMessage('');
      onError(null);
      try {
        await action(values);
        setData(await api.learningContent(scope, classId));
        setMessage(confirmation);
        if (teacher) form.reset();
      } catch (error) {
        onError(error);
      } finally {
        setBusy(false);
      }
    };
  }

  const studentAnswer = assignment && data?.submissions?.find(row => row.content_id === assignment.id)?.answer;
  return <section>
    <h3>Tài liệu và bài tập</h3>
    {message && <p role="status">{message}</p>}
    {assignment && <section className="detail-section">
      <h4 tabIndex={-1} ref={assignmentHeading}>{teacher ? 'Bài nộp' : 'Bài làm'} · {assignment.title}</h4>
      {teacher ? <PaginatedTable label={'Bài nộp cho ' + assignment.title} key={assignment.id}
        rows={data.submissions.filter(row => row.content_id === assignment.id)} columns={['Học viên', 'Bài làm']}
        empty="Chưa có học viên nộp bài." renderRow={row => <tr key={row.enrollment_id}>
          <td>{row.full_name}</td><td style={{ overflowWrap: 'anywhere' }}>{row.answer}</td>
        </tr>} /> : <form key={assignment.id} onSubmit={submit(async values => {
          await api.submitAssignment(classId, assignment.id, values.answer);
          setAssignment(null);
        }, 'Đã lưu bài nộp.')}>
          <label>Bài làm<textarea name="answer" defaultValue={studentAnswer ?? ''} maxLength={4000} required /></label>
          <button disabled={busy}>{studentAnswer ? 'Lưu bài làm' : 'Nộp bài'}</button>
        </form>}
      <button className="outline" type="button" disabled={busy} onClick={() => setAssignment(null)}>Đóng</button>
    </section>}
    {teacher && <form onSubmit={submit(values => api.publishLearningContent(classId, values), 'Đã đăng nội dung.')}>
      <fieldset disabled={busy}>
        <label>Loại nội dung<select name="kind">
          <option value="MATERIAL">Tài liệu</option><option value="ASSIGNMENT">Bài tập</option>
        </select></label>
        <label>Tiêu đề<input name="title" maxLength={150} required /></label>
        <label>Nội dung hoặc liên kết<textarea name="content" maxLength={4000} required /></label>
        <button>Đăng nội dung</button>
      </fieldset>
    </form>}
    {data && <PaginatedTable label="Tài liệu và bài tập" rows={data.items} empty="Chưa có tài liệu hoặc bài tập."
      columns={['Loại', 'Tiêu đề', 'Nội dung', 'Thao tác']} renderRow={item => {
        const isAssignment = item.kind === 'ASSIGNMENT';
        const hasAnswer = data.submissions.some(row => row.content_id === item.id);
        const link = !isAssignment && /^https?:\/\/[^\s]+$/i.test(item.content);
        return <tr key={item.id}>
          <td>{isAssignment ? 'Bài tập' : 'Tài liệu'}</td><td>{item.title}</td>
          <td style={{ overflowWrap: 'anywhere' }}>{link ? <a href={item.content} target="_blank" rel="noreferrer">Mở tài liệu</a> : item.content}</td>
          <td>{isAssignment ? <button className="outline" disabled={busy} onClick={() => setAssignment({ ...item })}>
            {teacher ? 'Xem bài nộp' : hasAnswer ? 'Sửa bài làm' : 'Làm bài'}
          </button> : '—'}</td>
        </tr>;
      }} />}
  </section>;
}
