import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { PenSquare, Building2, Plus, Trash2, Star, CheckCircle, ArrowLeft, ArrowRight, Sparkles, Search, Calendar, Flag } from 'lucide-react';
import { companyService } from '../services/companyService';
import { experienceService } from '../services/experienceService';
import { availableTopics, roundTypes } from '../services/options';
import type { ApiError, Company, LogRoundData } from '../types';
import Reveal from '../components/common/Reveal';
import RevealText from '../components/common/RevealText';
import MagneticButton from '../components/common/MagneticButton';
import Select from '../components/common/Select';

const toOptions = (xs: readonly string[]) => xs.map(x => ({ value: x, label: x }));

const emptyRound: LogRoundData = {
  roundNumber: 1,
  roundType: 'Online Assessment',
  outcome: 'Passed',
  difficulty: 3,
  questionsAsked: '',
  topics: [],
  preparationTips: '',
};

export default function LogExperience() {
  const navigate = useNavigate();
  const [step, setStep] = useState(1);
  const [companyId, setCompanyId] = useState<number | null>(null);
  const [applicationType, setApplicationType] = useState<'On-Campus' | 'Off-Campus'>('On-Campus');
  const [applicationDate, setApplicationDate] = useState('');
  const [finalOutcome, setFinalOutcome] = useState<string>('In Progress');
  const [offerLpa, setOfferLpa] = useState('');
  const [roleOffered, setRoleOffered] = useState('');
  const [rounds, setRounds] = useState<LogRoundData[]>([{ ...emptyRound }]);
  const [submitting, setSubmitting] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [companies, setCompanies] = useState<Company[]>([]);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    companyService.getCompanies({ search: '', sector: 'all', sortBy: 'name', sortOrder: 'asc' })
      .then(setCompanies)
      .catch(() => setSubmitError("Couldn't load companies. Check that the backend is running."));
  }, []);

  const filteredCompanies = companies.filter(c =>
    c.name.toLowerCase().includes(searchQuery.toLowerCase())
  );


  const addRound = () => {
    setRounds(prev => [...prev, { ...emptyRound, roundNumber: prev.length + 1 }]);
  };

  const removeRound = (index: number) => {
    if (rounds.length > 1) {
      setRounds(prev => prev.filter((_, i) => i !== index).map((r, i) => ({ ...r, roundNumber: i + 1 })));
    }
  };

  const updateRound = (index: number, field: keyof LogRoundData, value: string | number | string[]) => {
    setRounds(prev => prev.map((r, i) => i === index ? { ...r, [field]: value } : r));
  };

  const toggleTopic = (roundIndex: number, topic: string) => {
    setRounds(prev => prev.map((r, i) => {
      if (i !== roundIndex) return r;
      const topics = r.topics.includes(topic)
        ? r.topics.filter(t => t !== topic)
        : [...r.topics, topic];
      return { ...r, topics };
    }));
  };

  const validate = (): boolean => {
    const newErrors: Record<string, string> = {};
    if (step === 1) {
      if (!companyId) newErrors.company = 'Please select a company';
      if (!applicationDate) newErrors.date = 'Please enter the application date';
      const lpa = Number(offerLpa);
      if (finalOutcome === 'Selected' && offerLpa && (!Number.isFinite(lpa) || lpa < 0.5 || lpa > 200)) {
        newErrors.offer = 'Enter the offer in LPA, between 0.5 and 200';
      }
    }
    if (step === 2) {
      rounds.forEach((round, i) => {
        if (round.questionsAsked.length < 50) {
          newErrors[`round-${i}-questions`] = 'Please provide detailed questions (min 50 characters)';
        }
        if (round.topics.length === 0) {
          newErrors[`round-${i}-topics`] = 'Please select at least one topic';
        }
      });
    }
    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  const handleNext = () => {
    if (validate()) setStep(prev => prev + 1);
  };

  const handleSubmit = async () => {
    if (!validate() || !companyId) return;
    setSubmitting(true);
    setSubmitError(null);
    try {
      await experienceService.logExperience({
        companyId,
        applicationType,
        applicationDate,
        finalOutcome: finalOutcome as 'Selected' | 'Rejected' | 'In Progress' | 'Withdrew',
        ...(finalOutcome === 'Selected' && offerLpa ? { compensationOffered: Number(offerLpa) } : {}),
        ...(finalOutcome === 'Selected' && roleOffered.trim() ? { roleOffered: roleOffered.trim() } : {}),
        rounds,
      });
      setSubmitted(true);
    } catch (err) {
      // The API explains rejections (e.g. a duplicate log within 30 days); show that as-is
      setSubmitError((err as ApiError).response?.data?.message ?? "Couldn't submit right now. Please try again.");
    } finally {
      setSubmitting(false);
    }
  };

  if (submitted) {
    return (
      <div className="max-w-lg mx-auto text-center py-16 animate-slide-up relative">
        {/* Ambient background */}
        <div className="pointer-events-none absolute inset-0 -z-10 overflow-hidden">
        </div>
        <div className="w-20 h-20 rounded-full bg-success-500/20 flex items-center justify-center mx-auto mb-6 animate-scale-in">
          <CheckCircle className="w-10 h-10 text-success-400" />
        </div>
        <RevealText as="h2" className="text-2xl font-semibold text-white mb-3" text="Experience Logged! 🎉" mode="words" stagger={40} />
        <p className="text-surface-300 mb-8 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>
          Thank you for sharing your interview experience. You're helping future batches prepare better.
        </p>
        <div className="flex items-center gap-3 justify-center">
          <MagneticButton onClick={() => navigate('/companies')} className="px-6 py-2.5 rounded-full border border-white/10 text-surface-200 hover:bg-white/[0.06] transition-colors text-sm font-medium">
            Browse Companies
          </MagneticButton>
          <MagneticButton onClick={() => { setSubmitted(false); setStep(1); setCompanyId(null); setOfferLpa(''); setRoleOffered(''); setRounds([{ ...emptyRound }]); }} className="px-6 py-2.5 rounded-full bg-primary-600 text-white text-sm font-medium transition-all">
            Log Another
          </MagneticButton>
        </div>
      </div>
    );
  }

  return (
    <div ref={containerRef} className="max-w-3xl mx-auto space-y-6 animate-fade-in relative" style={{ willChange: 'transform' }}>

      {/* Header */}
      <Reveal delay={0}>
        <div>
          <h1 className="text-xl font-semibold tracking-tight text-white flex items-center gap-2 animate-slide-up">
            <PenSquare className="w-5 h-5 text-surface-400" />
            Log Interview Experience
          </h1>
          <p className="text-surface-400 mt-1 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>Help future batches prepare better by sharing your experience</p>
        </div>
      </Reveal>

      {/* Progress Bar */}
      <Reveal delay={100}>
        <div className="flex items-center gap-2">
          {['Company', 'Round Details', 'Review'].map((label, i) => (
            <Reveal key={i} delay={i * 80} className="flex items-center gap-2 flex-1 animate-slide-in-right" style={{ animationFillMode: 'both' }}>
              <div className={`flex items-center gap-2 flex-1 ${i + 1 <= step ? 'opacity-100' : 'opacity-40'}`}>
                <div className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-semibold transition-all duration-500 ${
                  i + 1 < step ? 'bg-success-500 text-white' : i + 1 === step ? 'bg-primary-600 text-white' : 'bg-surface-700 text-surface-400'
                }`}>
                  {i + 1 < step ? '✓' : i + 1}
                </div>
                <span className="text-xs font-medium text-surface-300 hidden sm:block">{label}</span>
                {i < 2 && <div className={`flex-1 h-0.5 ${i + 1 < step ? 'bg-success-500' : 'bg-surface-700'}`} />}
              </div>
            </Reveal>
          ))}
        </div>
      </Reveal>

      {/* Step Content */}
      <Reveal delay={150}>
        <div className="glass-strong rounded-lg p-6 border border-white/10 relative overflow-hidden group">

          {/* Step 1: Company Selection */}
          {step === 1 && (
            <div className="space-y-5 animate-fade-in relative z-10">
              <RevealText as="h2" className="text-lg font-semibold text-white" text="Select Company & Details" mode="words" stagger={35} />

              {/* Company Search */}
              <Reveal delay={0} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                <div>
                  <label className="block text-sm font-medium text-surface-200 mb-2 flex items-center gap-2">
                    <Search className="w-4 h-4 text-primary-400" />
                    Company *
                  </label>
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Search companies..."
                    className="input-dark w-full px-4 py-2.5 rounded-md text-sm mb-2"
                    id="company-search"
                  />
                  {errors.company && <p className="text-danger-400 text-xs mt-1 animate-shake">{errors.company}</p>}
                  <div className="grid grid-cols-2 md:grid-cols-3 gap-2 max-h-48 overflow-y-auto">
                    {filteredCompanies.map((c, idx) => (
                      <Reveal key={c.id} delay={idx * 30} className="animate-scale-in" style={{ animationFillMode: 'both' }}>
                        <button
                          onClick={() => { setCompanyId(c.id); setSearchQuery(c.name); }}
                          className={`p-3 rounded-md text-left text-sm transition-all duration-300 ${
                            companyId === c.id
                              ? 'bg-primary-600/20 border border-primary-500/30 text-primary-300'
                              : 'bg-white/[0.05] border border-white/5 text-surface-200 hover:bg-white/[0.08] hover:border-white/10'
                          }`}>
                          <p className="font-medium truncate">{c.name}</p>
                          <p className="text-xs text-surface-400">{c.sector}</p>
                        </button>
                      </Reveal>
                    ))}
                  </div>
                </div>
              </Reveal>

              {/* Application Type */}
              <Reveal delay={100} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                <div>
                  <label className="block text-sm font-medium text-surface-200 mb-2 flex items-center gap-2">
                    <Flag className="w-4 h-4 text-primary-400" />
                    Application Type
                  </label>
                  <div className="flex gap-3">
                    {['On-Campus', 'Off-Campus'].map((type) => (
                      <button
                        key={type}
                        onClick={() => setApplicationType(type as 'On-Campus' | 'Off-Campus')}
                        className={`flex-1 py-2.5 rounded-full text-sm font-medium transition-all duration-300 ${
                          applicationType === type
                            ? 'bg-primary-600/20 border border-primary-500/30 text-primary-300'
                            : 'bg-white/[0.05] border border-white/5 text-surface-300 hover:bg-white/[0.08] hover:border-white/10'
                        }`}>
                        {type}
                      </button>
                    ))}
                  </div>
                </div>
              </Reveal>

              {/* Date & Outcome */}
              <Reveal delay={200} className="grid grid-cols-2 gap-4 animate-slide-up" style={{ animationFillMode: 'both' }}>
                <div>
                  <label className="block text-sm font-medium text-surface-200 mb-2 flex items-center gap-2">
                    <Calendar className="w-4 h-4 text-primary-400" />
                    Application Date *
                  </label>
                  <input type="date" max={new Date().toISOString().slice(0, 10)} value={applicationDate} onChange={(e) => setApplicationDate(e.target.value)}
                    className="input-dark w-full px-4 py-2.5 rounded-md text-sm" id="app-date" />
                  {errors.date && <p className="text-danger-400 text-xs mt-1 animate-shake">{errors.date}</p>}
                </div>
                <div>
                  <label className="block text-sm font-medium text-surface-200 mb-2 flex items-center gap-2">
                    <Flag className="w-4 h-4 text-primary-400" />
                    Final Outcome
                  </label>
                  <Select value={finalOutcome} onChange={setFinalOutcome} id="outcome-select"
                    className="w-full px-4 py-2.5 text-sm" options={toOptions(['Selected', 'Rejected', 'In Progress', 'Withdrew'])} />
                </div>
              </Reveal>

              {finalOutcome === 'Selected' && (
                <div className="grid grid-cols-2 gap-4 animate-slide-up">
                  <div>
                    <label htmlFor="offer-lpa" className="block text-sm font-medium text-surface-200 mb-2">Offer (LPA, optional)</label>
                    <input id="offer-lpa" type="number" inputMode="decimal" min={0.5} max={200} step={0.1} value={offerLpa}
                      onChange={(e) => setOfferLpa(e.target.value)} placeholder="e.g. 18"
                      className="input-dark w-full px-4 py-2.5 rounded-md text-sm" />
                    {errors.offer && <p className="text-danger-400 text-xs mt-1 animate-shake">{errors.offer}</p>}
                  </div>
                  <div>
                    <label htmlFor="role-offered" className="block text-sm font-medium text-surface-200 mb-2">Role (optional)</label>
                    <input id="role-offered" type="text" maxLength={100} value={roleOffered}
                      onChange={(e) => setRoleOffered(e.target.value)} placeholder="e.g. SDE"
                      className="input-dark w-full px-4 py-2.5 rounded-md text-sm" />
                  </div>
                  <p className="col-span-2 -mt-2 text-xs text-surface-400">
                    Others only ever see ranges, and only once 5+ students reported an offer here.
                  </p>
                </div>
              )}
            </div>
          )}

          {/* Step 2: Round Details */}
          {step === 2 && (
            <div className="space-y-6 animate-fade-in relative z-10">
              <Reveal delay={0} className="flex items-center justify-between animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                <RevealText as="h2" className="text-lg font-semibold text-white" text="Round Details" mode="words" stagger={35} />
                <MagneticButton onClick={addRound} className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-primary-600/20 text-primary-300 text-xs font-medium hover:bg-primary-600/30 transition-colors" id="add-round-btn">
                  <Plus className="w-3.5 h-3.5" /> Add Round
                </MagneticButton>
              </Reveal>

              {rounds.map((round, i) => (
                <Reveal key={i} delay={i * 100} className="p-5 rounded-md bg-white/[0.03] border border-white/5 space-y-4 animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <div className="flex items-center justify-between">
                    <RevealText as="h3" className="text-sm font-semibold text-primary-300" text={`Round ${round.roundNumber}`} mode="chars" stagger={30} />
                    {rounds.length > 1 && (
                      <button onClick={() => removeRound(i)} className="text-danger-400 hover:text-danger-300 p-1 transition-colors group">
                        <Trash2 className="w-4 h-4 group-hover:rotate-90 transition-transform" />
                      </button>
                    )}
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <Reveal delay={0} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                      <label className="block text-xs font-medium text-surface-300 mb-1">Round Type</label>
                      <Select value={round.roundType} onChange={(v) => updateRound(i, 'roundType', v)} aria-label="Round type"
                        className="w-full px-3 py-2 text-sm" options={toOptions(roundTypes)} />
                    </Reveal>
                    <Reveal delay={50} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                      <label className="block text-xs font-medium text-surface-300 mb-1">Outcome</label>
                      <Select value={round.outcome} onChange={(v) => updateRound(i, 'outcome', v)} aria-label="Round outcome"
                        className="w-full px-3 py-2 text-sm" options={toOptions(['Passed', 'Failed', 'Pending'])} />
                    </Reveal>
                  </div>

                  {/* Difficulty */}
                  <Reveal delay={100} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                    <label className="block text-xs font-medium text-surface-300 mb-2">Difficulty</label>
                    <div className="flex items-center gap-1">
                      {[1, 2, 3, 4, 5].map((star) => (
                        <button key={star} onClick={() => updateRound(i, 'difficulty', star)} type="button" className="p-0.5 group">
                          <Star className={`w-6 h-6 transition-all duration-300 ${star <= round.difficulty ? 'text-warning-400 fill-current' : 'text-surface-600'}`} />
                        </button>
                      ))}
                      <span className="text-xs text-surface-400 ml-2">{round.difficulty}/5</span>
                    </div>
                  </Reveal>

                  {/* Questions */}
                  <Reveal delay={150} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                    <label className="block text-xs font-medium text-surface-300 mb-1">
                      Questions Asked * <span className="text-surface-500">({round.questionsAsked.length}/50 min)</span>
                    </label>
                    <textarea value={round.questionsAsked} onChange={(e) => updateRound(i, 'questionsAsked', e.target.value)}
                      placeholder="Describe the questions asked in detail..."
                      className="input-dark w-full px-3 py-2 rounded-lg text-sm min-h-[100px] resize-y" />
                    {errors[`round-${i}-questions`] && <p className="text-danger-400 text-xs mt-1 animate-shake">{errors[`round-${i}-questions`]}</p>}
                  </Reveal>

                  {/* Topics */}
                  <Reveal delay={200} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                    <label className="block text-xs font-medium text-surface-300 mb-2 flex items-center gap-2">
                      Topics * {errors[`round-${i}-topics`] && <span className="text-danger-400">({errors[`round-${i}-topics`]})</span>}
                    </label>
                    <div className="flex flex-wrap gap-1.5 max-h-32 overflow-y-auto">
                      {availableTopics.map((topic) => (
                        <button key={topic} type="button" onClick={() => toggleTopic(i, topic)}
                          className={`px-2.5 py-1 rounded-full text-xs font-medium transition-all duration-200 ${
                            round.topics.includes(topic)
                              ? 'bg-primary-600/25 text-primary-300 border border-primary-500/30'
                              : 'bg-white/[0.05] text-surface-400 border border-white/5 hover:text-surface-200 hover:border-white/10'
                          }`}>
                          {topic}
                        </button>
                      ))}
                    </div>
                  </Reveal>

                  {/* Tips */}
                  <Reveal delay={250} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                    <label className="block text-xs font-medium text-surface-300 mb-1">Preparation Tips (Optional)</label>
                    <textarea value={round.preparationTips} onChange={(e) => updateRound(i, 'preparationTips', e.target.value)}
                      placeholder="Any advice for future candidates..."
                      className="input-dark w-full px-3 py-2 rounded-lg text-sm min-h-[60px] resize-y" />
                  </Reveal>
                </Reveal>
              ))}
            </div>
          )}

          {/* Step 3: Review */}
          {step === 3 && (
            <div className="space-y-5 animate-fade-in relative z-10">
              <Reveal delay={0} className="animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                <RevealText as="h2" className="text-lg font-semibold text-white flex items-center gap-2" text="Review Your Experience" mode="words" stagger={35} />
                <Sparkles className="w-5 h-5 text-primary-400" />
              </Reveal>

              <Reveal delay={100} className="p-4 rounded-md bg-white/[0.03] border border-white/5 animate-scale-in" style={{ animationFillMode: 'both' }}>
                <div className="flex items-center gap-3 mb-3">
                  <Building2 className="w-5 h-5 text-primary-400" />
                  <span className="font-semibold text-white">{companies.find(c => c.id === companyId)?.name || 'Unknown'}</span>
                  <span className="text-xs text-surface-400">{applicationType} · {applicationDate}</span>
                </div>
                <p className="text-sm text-surface-300">Outcome: <span className="font-medium text-surface-100">{finalOutcome}</span>
                  {finalOutcome === 'Selected' && offerLpa && <span className="text-surface-400"> · {offerLpa} LPA{roleOffered && `, ${roleOffered}`}</span>}
                </p>
                <p className="text-sm text-surface-300 mt-1">Rounds logged: <span className="font-medium text-surface-100">{rounds.length}</span></p>
              </Reveal>

              {rounds.map((round, i) => (
                <Reveal key={i} delay={i * 80 + 200} className="p-4 rounded-md bg-white/[0.03] border border-white/5 animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <div className="flex items-center justify-between mb-2">
                    <RevealText as="h4" className="text-sm font-semibold text-primary-300" text={`Round ${round.roundNumber}: ${round.roundType}`} mode="chars" stagger={25} />
                    <div className="flex items-center gap-2">
                      <span className={`text-xs font-medium ${round.outcome === 'Passed' ? 'text-success-400' : round.outcome === 'Failed' ? 'text-danger-400' : 'text-surface-400'}`}>
                        {round.outcome}
                      </span>
                      <div className="flex">{[...Array(round.difficulty)].map((_, s) => <Star key={s} className="w-3 h-3 text-warning-400 fill-current" style={{ animationDelay: s * 80 + 'ms' }} />)}</div>
                    </div>
                  </div>
                  <p className="text-xs text-surface-300 line-clamp-2 animate-fade-in" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>{round.questionsAsked}</p>
                  <div className="flex flex-wrap gap-1 mt-2">
                    {round.topics.map(t => <span key={t} className="text-xs px-2 py-0.5 bg-primary-500/10 text-primary-300 rounded animate-scale-in" style={{ animationDelay: round.topics.indexOf(t) * 50 + 200 + 'ms', animationFillMode: 'both' }}>{t}</span>)}
                  </div>
                </Reveal>
              ))}
            </div>
          )}

          {submitError && (
            <p role="alert" className="mt-6 rounded-full border border-danger-500/25 bg-danger-500/10 px-4 py-2 text-sm text-danger-300">{submitError}</p>
          )}

          {/* Navigation Buttons */}
          <Reveal delay={step === 3 ? 300 : 200} className="flex items-center gap-3 mt-8 pt-6 border-t border-white/5 animate-slide-up" style={{ animationFillMode: 'both' }}>
            {step > 1 && (
              <button onClick={() => setStep(prev => prev - 1)}
                className="flex items-center gap-2 px-5 py-2.5 rounded-full border border-white/10 text-surface-200 hover:bg-white/[0.06] transition-colors text-sm font-medium group">
                <ArrowLeft className="w-4 h-4 group-hover:-translate-x-1 transition-transform" /> Back
              </button>
            )}
            <div className="flex-1" />
            {step < 3 ? (
              <MagneticButton onClick={handleNext} className="flex items-center gap-2 px-6 py-2.5 rounded-full bg-surface-100 hover:bg-white text-surface-950 text-sm font-semibold transition-all" id="next-step-btn">
                Next <ArrowRight className="w-4 h-4 group-hover:translate-x-1 transition-transform" />
              </MagneticButton>
            ) : (
              <MagneticButton onClick={handleSubmit} disabled={submitting} className="flex items-center gap-2 px-6 py-2.5 rounded-full bg-surface-100 hover:bg-white !text-surface-950 text-white text-sm font-semibold transition-all disabled:opacity-50" id="submit-experience-btn">
                {submitting ? <div className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" /> : <CheckCircle className="w-4 h-4" />}
                Submit Experience
              </MagneticButton>
            )}
          </Reveal>
        </div>
      </Reveal>
    </div>
  );
}
