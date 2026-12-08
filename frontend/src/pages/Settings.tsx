import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Settings as SettingsIcon, Mail, Download, Trash2 } from 'lucide-react';
import { studentService } from '../services/studentService';
import { useAuth } from '../hooks/useAuth';
import type { ApiError, StudentSettings } from '../types';

type EmailKey = 'emailInstant' | 'emailDigest';

const EMAIL_OPTIONS: { key: EmailKey; title: string; body: string }[] = [
  { key: 'emailInstant', title: 'New experiences at saved companies', body: 'An email as soon as someone logs an interview at a company you saved.' },
  { key: 'emailDigest', title: 'Weekly digest', body: 'Monday morning: what was logged at your saved companies that week. Skipped when nothing is new.' },
];

export default function Settings() {
  const navigate = useNavigate();
  const { logout } = useAuth();
  const [settings, setSettings] = useState<StudentSettings | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState(false);
  const [password, setPassword] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  useEffect(() => {
    studentService.getSettings().then(setSettings).catch(() => setLoadError(true));
  }, []);

  // Optimistic: flip now, roll back if the server says no
  const toggle = (key: EmailKey) => {
    if (!settings) return;
    const previous = settings;
    const next = { ...settings, [key]: !settings[key] };
    setSettings(next);
    setSaveError(null);
    studentService.updateSettings({ emailInstant: next.emailInstant, emailDigest: next.emailDigest })
      .then(setSettings)
      .catch(() => { setSettings(previous); setSaveError("Couldn't save that. Try again."); });
  };

  const download = async () => {
    setExporting(true);
    setExportError(false);
    try {
      const blob = await studentService.exportData();
      const href = URL.createObjectURL(blob);
      const a = Object.assign(document.createElement('a'), { href, download: 'mytrackify-data.json' });
      a.click();
      URL.revokeObjectURL(href);
    } catch {
      setExportError(true);
    } finally {
      setExporting(false);
    }
  };

  const deleteAccount = async (e: FormEvent) => {
    e.preventDefault();
    setDeleting(true);
    setDeleteError(null);
    try {
      await studentService.deleteAccount(password);
      logout();
      navigate('/', { replace: true });
    } catch (err) {
      setDeleteError((err as ApiError).response?.data?.message ?? "Couldn't delete the account right now.");
      setDeleting(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-6 animate-fade-in">
      <h1 className="text-xl font-semibold tracking-tight text-white flex items-center gap-2">
        <SettingsIcon className="w-5 h-5 text-surface-400" /> Settings
      </h1>

      {/* Email */}
      <section className="glass rounded-lg p-6 border border-white/5" aria-labelledby="email-heading">
        <h2 id="email-heading" className="text-sm font-semibold text-white flex items-center gap-2">
          <Mail className="w-4 h-4 text-surface-400" /> Email
        </h2>
        {loadError && <p className="mt-3 text-sm text-surface-400">Couldn't load your settings.</p>}
        {settings && !settings.emailAvailable && (
          <p className="mt-3 text-xs text-warning-400">This server has no email set up yet, so nothing will be sent until it is.</p>
        )}
        <div className="mt-4 space-y-4">
          {EMAIL_OPTIONS.map(o => (
            <div key={o.key} className="flex items-start justify-between gap-6">
              <div>
                <p id={`${o.key}-label`} className="text-sm font-medium text-surface-100">{o.title}</p>
                <p className="text-xs text-surface-400 mt-0.5">{o.body}</p>
              </div>
              <button
                role="switch"
                aria-checked={!!settings?.[o.key]}
                aria-labelledby={`${o.key}-label`}
                disabled={!settings}
                onClick={() => toggle(o.key)}
                id={`toggle-${o.key}`}
                className={`relative h-6 w-11 shrink-0 rounded-full transition-colors disabled:opacity-40 ${settings?.[o.key] ? 'bg-primary-500' : 'bg-surface-600'}`}
              >
                <span className={`absolute top-0.5 h-5 w-5 rounded-full bg-white transition-all ${settings?.[o.key] ? 'left-[22px]' : 'left-0.5'}`} />
              </button>
            </div>
          ))}
        </div>
        {saveError && <p role="alert" className="mt-3 text-xs text-danger-400">{saveError}</p>}
      </section>

      {/* Export */}
      <section className="glass rounded-lg p-6 border border-white/5" aria-labelledby="export-heading">
        <h2 id="export-heading" className="text-sm font-semibold text-white flex items-center gap-2">
          <Download className="w-4 h-4 text-surface-400" /> Your data
        </h2>
        <p className="mt-2 text-sm text-surface-300">
          Download everything stored about you: profile, applications with every round you logged, saved companies and votes.
        </p>
        <button onClick={download} disabled={exporting} id="export-data"
          className="mt-4 rounded-full border border-white/10 px-4 py-2 text-sm font-medium text-surface-100 hover:bg-white/[0.06] disabled:opacity-50">
          {exporting ? 'Preparing…' : 'Download my data (JSON)'}
        </button>
        {exportError && <p role="alert" className="mt-2 text-xs text-danger-400">Couldn't prepare the download. Try again.</p>}
      </section>

      {/* Delete */}
      <section className="rounded-lg p-6 border border-danger-500/25 bg-danger-500/[0.04]" aria-labelledby="delete-heading">
        <h2 id="delete-heading" className="text-sm font-semibold text-danger-400 flex items-center gap-2">
          <Trash2 className="w-4 h-4" /> Delete account
        </h2>
        <p className="mt-2 text-sm text-surface-300">
          This permanently removes your account and everything tied to it, including the interview experiences you logged.
          Company statistics are recalculated without them. It can't be undone.
        </p>
        <form onSubmit={deleteAccount} className="mt-4 space-y-3">
          <label className="block">
            <span className="block text-xs text-surface-300">Confirm with your password</span>
            <input type="password" autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)}
              className="input-dark mt-1 block w-full max-w-xs rounded-full px-4 py-2 text-sm" id="delete-password" />
          </label>
          <label className="flex items-center gap-2 text-xs text-surface-300">
            <input type="checkbox" checked={confirmDelete} onChange={e => setConfirmDelete(e.target.checked)} id="delete-confirm" />
            I understand this deletes my data for good
          </label>
          {deleteError && <p role="alert" className="text-xs text-danger-400">{deleteError}</p>}
          <button type="submit" disabled={!password || !confirmDelete || deleting} id="delete-account"
            className="rounded-full bg-danger-500 px-4 py-2 text-sm font-medium text-white hover:bg-danger-400 disabled:opacity-40">
            {deleting ? 'Deleting…' : 'Delete my account'}
          </button>
        </form>
      </section>
    </div>
  );
}
