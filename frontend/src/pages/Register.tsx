import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { Link } from 'react-router-dom';
import { ArrowRight, ArrowLeft } from 'lucide-react';
import AuthShell from '../components/layout/AuthShell';
import Select from '../components/common/Select';

const branches = [
  'Computer Science & Engineering',
  'Information Technology',
  'Electronics & Communication',
  'Electrical Engineering',
  'Mechanical Engineering',
  'Civil Engineering',
  'Chemical Engineering',
  'Other',
];

const cgpaRanges = ['9.0-10.0', '8.5-9.0', '8.0-8.5', '7.5-8.0', '7.0-7.5', '6.5-7.0', '6.0-6.5', 'Below 6.0'];

export default function Register() {
  const { register, error, clearError, isLoading } = useAuth();
  const navigate = useNavigate();
  const [step, setStep] = useState(1);
  const [formData, setFormData] = useState({
    email: '',
    password: '',
    confirmPassword: '',
    collegeId: '',
    graduationYear: 2025,
    branch: '',
    cgpaRange: '',
  });
  const [localError, setLocalError] = useState('');
  const [shake, setShake] = useState(false);


  // a shake flags the step where validation failed
  useEffect(() => {
    if (!localError && !error) return;
    const showId = setTimeout(() => setShake(true), 0);
    const hideId = setTimeout(() => setShake(false), 450);
    return () => {
      clearTimeout(showId);
      clearTimeout(hideId);
    };
  }, [localError, error]);

  const updateField = (field: string, value: string | number) => {
    setFormData(prev => ({ ...prev, [field]: value }));
    setLocalError('');
    clearError();
  };

  const handleNext = () => {
    if (step === 1) {
      if (!formData.email || !formData.password) {
        setLocalError('Please fill in all fields');
        return;
      }
      if (formData.password.length < 6) {
        setLocalError('Password must be at least 6 characters');
        return;
      }
      if (formData.password !== formData.confirmPassword) {
        setLocalError('Passwords do not match');
        return;
      }
    }
    setStep(prev => prev + 1);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!formData.branch || !formData.cgpaRange) {
      setLocalError('Please fill in all fields');
      return;
    }
    try {
      await register({
        email: formData.email,
        password: formData.password,
        collegeId: formData.collegeId,
        graduationYear: formData.graduationYear,
        branch: formData.branch,
        cgpaRange: formData.cgpaRange,
      });
      navigate('/dashboard');
    } catch {
      // auth state already reflects the failure
    }
  };

  const displayError = localError || error;

  const field = 'input-dark w-full rounded-md px-3 py-2 text-sm';
  const label = 'label-mono mb-1.5 block';

  return (
    <AuthShell
      title={step === 1 ? 'Create your account' : 'Academic details'}
      subtitle={<span className="font-mono text-xs">Step {step} of 2 · {step === 1 ? 'Account' : 'Academics'}</span>}
      footer={<>Already have an account? <Link to="/login" className="text-surface-100 hover:underline underline-offset-4">Sign in</Link></>}
    >
      <div className="-mt-3 mb-6 grid grid-cols-2 gap-1.5" aria-hidden="true">
        {[1, 2].map((s) => (
          <span key={s} className={`h-0.5 rounded-full transition-colors ${s <= step ? 'bg-primary-400' : 'bg-surface-700'}`} />
        ))}
      </div>

      {displayError && (
        <div role="alert" className="mb-5 flex items-center gap-2 rounded-md border border-danger-400/25 px-3 py-2 text-sm text-danger-400">
          <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-danger-400" />
          {displayError}
        </div>
      )}

      <form onSubmit={step === 2 ? handleSubmit : (e) => { e.preventDefault(); handleNext(); }}>
        {step === 1 && (
          <div className={`space-y-4 ${shake ? 'animate-shake' : ''}`}>
            <div>
              <label className={label} htmlFor="reg-email">Email</label>
              <input id="reg-email" type="email" value={formData.email} onChange={(e) => updateField('email', e.target.value)}
                placeholder="you@college.edu" className={field} autoComplete="email" required />
            </div>
            <div>
              <label className={label} htmlFor="reg-college-id">College ID</label>
              <input id="reg-college-id" type="text" value={formData.collegeId} onChange={(e) => updateField('collegeId', e.target.value)}
                placeholder="CS2025042" className={field} required />
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className={label} htmlFor="reg-password">Password</label>
                <input id="reg-password" type="password" value={formData.password} onChange={(e) => updateField('password', e.target.value)}
                  placeholder="Min 6 characters" className={field} autoComplete="new-password" required minLength={6} />
              </div>
              <div>
                <label className={label} htmlFor="reg-confirm-password">Confirm</label>
                <input id="reg-confirm-password" type="password" value={formData.confirmPassword} onChange={(e) => updateField('confirmPassword', e.target.value)}
                  placeholder="••••••••" className={field} autoComplete="new-password" required />
              </div>
            </div>
          </div>
        )}

        {step === 2 && (
          <div className={`space-y-4 ${shake ? 'animate-shake' : ''}`}>
            <div>
              <label className={label} htmlFor="reg-year">Graduation year</label>
              <Select id="reg-year" value={String(formData.graduationYear)} onChange={(v) => updateField('graduationYear', parseInt(v))}
                className={field} options={[2024, 2025, 2026, 2027, 2028].map(y => ({ value: String(y), label: String(y) }))} />
            </div>
            <div>
              <label className={label} htmlFor="reg-branch">Branch</label>
              <Select id="reg-branch" value={formData.branch} onChange={(v) => updateField('branch', v)}
                className={field} placeholder="Select branch" options={branches.map(b => ({ value: b, label: b }))} />
            </div>
            <div>
              <label className={label} htmlFor="reg-cgpa">CGPA range</label>
              <Select id="reg-cgpa" value={formData.cgpaRange} onChange={(v) => updateField('cgpaRange', v)}
                className={field} placeholder="Select range" options={cgpaRanges.map(r => ({ value: r, label: r }))} />
            </div>
          </div>
        )}

        <div className="mt-6 flex items-center gap-3">
          {step > 1 && (
            <button type="button" onClick={() => setStep(prev => prev - 1)}
              className="inline-flex items-center gap-1.5 rounded-full border border-surface-700 px-3 py-2 text-sm text-surface-200 hover:border-surface-600 hover:bg-surface-800">
              <ArrowLeft className="h-4 w-4" /> Back
            </button>
          )}
          <button type="submit" disabled={isLoading} id={step === 1 ? 'next-step-btn' : 'register-submit'}
            className="ml-auto inline-flex items-center gap-2 rounded-full bg-surface-100 px-4 py-2 text-sm font-medium text-surface-950 hover:bg-white disabled:opacity-50">
            {isLoading
              ? <span className="h-4 w-4 animate-spin rounded-full border-2 border-surface-950 border-t-transparent" />
              : <>{step === 1 ? 'Continue' : 'Create account'} <ArrowRight className="h-4 w-4" /></>}
          </button>
        </div>
      </form>
    </AuthShell>
  );
}
