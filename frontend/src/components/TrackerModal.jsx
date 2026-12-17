import { useState, useEffect } from 'react';

const emptyForm = {
  name: '',
  description: '',
  columnsText: '',
  emptyMessage: '',
  fallbackKeywords: '',
};

export default function TrackerModal({ open, onClose, onSave, initial }) {
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (initial) {
      setForm({
        name: initial.name || '',
        description: initial.description || '',
        columnsText: (initial.columns || []).join(', '),
        emptyMessage: initial.emptyMessage || '',
        fallbackKeywords: initial.fallbackKeywords || '',
      });
    } else {
      setForm(emptyForm);
    }
    setError(null);
  }, [initial, open]);

  if (!open) return null;

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((f) => ({ ...f, [name]: value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    const columns = form.columnsText
      .split(',')
      .map((c) => c.trim())
      .filter(Boolean);
    if (!form.name.trim()) {
      setError('Table name is required.');
      return;
    }
    if (columns.length === 0) {
      setError('Add at least one column (comma-separated).');
      return;
    }
    setSaving(true);
    try {
      await onSave({
        name: form.name.trim(),
        description: form.description.trim(),
        columns,
        emptyMessage: form.emptyMessage.trim(),
        fallbackKeywords: form.fallbackKeywords.trim(),
      });
      onClose();
    } catch (err) {
      setError(err?.response?.data?.message || 'Could not save the tracker.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-ink/30 backdrop-blur-[2px]" onClick={onClose} />
      <div className="relative z-10 w-full max-w-xl max-h-[90vh] overflow-y-auto rounded-2xl border border-slate-200 bg-white shadow-xl">
        <div className="flex items-start justify-between border-b border-slate-100 px-6 py-5">
          <div>
            <p className="font-display text-xl font-semibold text-ink">{initial ? 'Edit tracker table' : 'Create a tracker table'}</p>
            <p className="mt-1 text-sm text-muted">Define what to look for and which fields to extract from matching emails.</p>
          </div>
          <button onClick={onClose} className="btn-ghost -mr-2" aria-label="Close">
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M6 6l12 12M18 6 6 18"/></svg>
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5 px-6 py-6">
          <div>
            <label className="label" htmlFor="name">Table name <span className="text-rose-500">*</span></label>
            <input id="name" name="name" className="input" placeholder="e.g. Job Applications" value={form.name} onChange={handleChange} required />
          </div>
          <div>
            <label className="label" htmlFor="description">Description (hint for classification)</label>
            <textarea id="description" name="description" className="input min-h-[80px]" placeholder="e.g. Emails about job applications I submitted, interview invites, or recruiter responses" value={form.description} onChange={handleChange} />
          </div>
          <div>
            <label className="label" htmlFor="columnsText">Columns to extract <span className="text-rose-500">*</span></label>
            <input id="columnsText" name="columnsText" className="input" placeholder="e.g. platform, role, skillsNeeded, applyLink" value={form.columnsText} onChange={handleChange} required />
            <p className="mt-1.5 text-xs text-muted">Comma-separated. Use names like <span className="font-mono">applyLink</span> or <span className="font-mono">url</span> to make a column clickable.</p>
          </div>
          <div>
            <label className="label" htmlFor="emptyMessage">Empty state message</label>
            <input id="emptyMessage" name="emptyMessage" className="input" placeholder="e.g. No job updates today." value={form.emptyMessage} onChange={handleChange} />
          </div>
          <div>
            <label className="label" htmlFor="fallbackKeywords">Fallback keywords (for rule-based mode)</label>
            <input id="fallbackKeywords" name="fallbackKeywords" className="input" placeholder="e.g. application, interview, recruiter, offer" value={form.fallbackKeywords} onChange={handleChange} />
            <p className="mt-1.5 text-xs text-muted">Comma-separated. Used when no Gemini key is set, or as a classification hint.</p>
          </div>

          {error && <div className="rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-800 ring-1 ring-rose-200">{error}</div>}

          <div className="flex items-center justify-end gap-3 border-t border-slate-100 pt-5">
            <button type="button" onClick={onClose} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary" disabled={saving}>
              {saving ? 'Saving...' : (initial ? 'Save changes' : 'Create table')}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
