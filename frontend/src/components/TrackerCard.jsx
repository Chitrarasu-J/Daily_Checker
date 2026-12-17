import { useState } from 'react';

function isLinkColumn(name) {
  const n = (name || '').toLowerCase();
  return n.includes('link') || n.includes('url') || n === 'apply' || n.includes('apply');
}

function isUrl(value) {
  return typeof value === 'string' && /^https?:\/\//i.test(value.trim());
}

export default function TrackerCard({ table, entries, loading, onEdit, onDelete }) {
  const [confirmDelete, setConfirmDelete] = useState(false);

  const handleDelete = async () => {
    if (!confirmDelete) {
      setConfirmDelete(true);
      setTimeout(() => setConfirmDelete(false), 3000);
      return;
    }
    await onDelete(table.id);
  };

  return (
    <div className="card overflow-hidden">
      <div className="flex flex-col gap-4 border-b border-slate-100 px-5 py-5 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <div className="flex items-center gap-3">
            <h3 className="font-display text-lg font-semibold text-ink truncate">{table.name}</h3>
            <span className="inline-flex items-center rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-semibold text-slate-600">
              {entries.length} {entries.length === 1 ? 'item' : 'items'}
            </span>
          </div>
          {table.description && <p className="mt-1.5 text-sm text-muted">{table.description}</p>}
        </div>
        <div className="flex items-center gap-2 shrink-0">
          <button onClick={() => onEdit(table)} className="btn-secondary px-3 py-2 text-xs">
            <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"/></svg>
            Edit
          </button>
          <button
            onClick={handleDelete}
            className={`inline-flex items-center gap-2 rounded-lg px-3 py-2 text-xs font-semibold transition ${confirmDelete ? 'bg-rose-600 text-white hover:bg-rose-700' : 'border border-slate-200 bg-white text-rose-600 hover:bg-rose-50'}`}
          >
            <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M3 6h18"/><path d="M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6"/><path d="M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2"/></svg>
            {confirmDelete ? 'Confirm delete' : 'Delete'}
          </button>
        </div>
      </div>

      <div className="px-5 py-4">
        {loading ? (
          <div className="flex items-center gap-3 py-10 justify-center text-muted">
            <span className="inline-block h-4 w-4 animate-spin rounded-full border-2 border-brand-600 border-t-transparent"></span>
            <span className="text-sm">Loading entries...</span>
          </div>
        ) : entries.length === 0 ? (
          <div className="py-10 text-center">
            <div className="mx-auto mb-3 flex h-10 w-10 items-center justify-center rounded-full bg-slate-100 text-slate-400">
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M22 12h-6l-2 3h-4l-2-3H2"/><path d="M5.45 5.11 2 12v5a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-5l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11Z"/></svg>
            </div>
            <p className="text-sm text-muted">{table.emptyMessage || 'Nothing matched today.'}</p>
          </div>
        ) : (
          <div className="overflow-x-auto -mx-1 px-1">
            <table className="min-w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs uppercase tracking-wider text-slate-500">
                  {table.columns.map((col) => (
                    <th key={col} className="whitespace-nowrap px-3 py-3 font-semibold">{col}</th>
                  ))}
                  <th className="whitespace-nowrap px-3 py-3 font-semibold">Email</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {entries.map((entry) => (
                  <tr key={entry.id} className="align-top hover:bg-slate-50/70">
                    {table.columns.map((col) => {
                      const value = entry.extractedData?.[col] ?? '';
                      const linkish = isLinkColumn(col) && isUrl(value);
                      return (
                        <td key={col} className="px-3 py-3 text-ink max-w-[280px]">
                          {linkish ? (
                            <a
                              href={value}
                              target="_blank"
                              rel="noreferrer"
                              className="inline-flex items-center gap-1.5 font-medium text-brand-700 underline decoration-brand-200 underline-offset-2 hover:text-brand-600 hover:decoration-brand-500 break-all"
                            >
                              Open link
                              <svg className="h-3.5 w-3.5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><path d="M15 3h6v6"/><path d="M10 14 21 3"/></svg>
                            </a>
                          ) : isUrl(value) ? (
                            <a href={value} target="_blank" rel="noreferrer" className="text-brand-700 underline decoration-brand-200 underline-offset-2 hover:text-brand-600 break-all">{value}</a>
                          ) : (
                            <span className="whitespace-pre-wrap break-words">{value || <span className="text-slate-300">—</span>}</span>
                          )}
                        </td>
                      );
                    })}
                    <td className="px-3 py-3">
                      {entry.mailLink ? (
                        <a
                          href={entry.mailLink}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-ink hover:bg-slate-50 hover:border-slate-300"
                        >
                          <svg className="h-3.5 w-3.5 text-slate-500" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7"/><rect x="2" y="5" width="20" height="14" rx="2"/></svg>
                          Open Email
                        </a>
                      ) : (
                        <span className="text-slate-300">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
