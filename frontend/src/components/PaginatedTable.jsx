import React, { useState } from 'react';

const pageSize = 20;

export default function PaginatedTable({ label, columns, rows, renderRow, rowKey, empty }) {
  const [page, setPage] = useState(1);
  if (!rows.length) return empty ? <p>{empty}</p> : null;
  const pageCount = Math.ceil(rows.length / pageSize);
  const currentPage = Math.min(page, pageCount);
  const start = (currentPage - 1) * pageSize;
  const rowRenderer = renderRow ?? (row => <tr key={rowKey(row)}>
    {columns.map(column => <td key={column.label} className={column.className}>{column.render(row)}</td>)}
  </tr>);
  return <>
    <div className="table-scroll">
      <table className="orders-table" aria-label={label}>
        <thead><tr>{columns.map(column => {
          const title = typeof column === 'string' ? column : column.label;
          return <th scope="col" key={title} className={column.className}>{title}</th>;
        })}</tr></thead>
        <tbody>{rows.slice(start, start + pageSize).map(rowRenderer)}</tbody>
      </table>
    </div>
    {pageCount > 1 && <div className="action-row pager">
      <button type="button" className="secondary" disabled={currentPage <= 1} onClick={() => setPage(currentPage - 1)}>Trang trước</button>
      <span aria-live="polite">Trang {currentPage}/{pageCount} · {rows.length} bản ghi</span>
      <button type="button" className="secondary" disabled={currentPage >= pageCount} onClick={() => setPage(currentPage + 1)}>Trang sau</button>
    </div>}
  </>;
}
