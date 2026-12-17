import { Fragment, useCallback, useEffect, useState, type ReactNode, type FormEvent } from 'react';
import {
  Activity,
  Archive,
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  BriefcaseBusiness,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock3,
  Download,
  FileText,
  Filter,
  History,
  Home,
  LogOut,
  Mail,
  Menu,
  MoreHorizontal,
  Plus,
  RefreshCw,
  Search,
  Settings,
  SlidersHorizontal,
  Trash2,
  Upload,
  User,
  Users,
  X,
  AlertCircle,
  Eye,
  EyeOff,
} from 'lucide-react';
import { api, demoMode } from './api';
import type {
  AcceptedCandidate,
  Check as Run,
  CheckResult,
  CriterionStatus,
  Profile,
  Resume,
  Vacancy,
} from './types';
type View = 'home' | 'resumes' | 'vacancies' | 'accepted' | 'history' | 'profile' | 'settings';
const nav: { id: View; label: string; icon: typeof Home }[] = [
  { id: 'home', label: 'Главная', icon: Home },
  { id: 'resumes', label: 'Резюме', icon: FileText },
  { id: 'vacancies', label: 'Вакансии', icon: BriefcaseBusiness },
  { id: 'accepted', label: 'Принятые кандидаты', icon: Users },
  { id: 'history', label: 'История проверок', icon: History },
];
const fmt = (v: string) =>
  new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'short', year: 'numeric' }).format(
    new Date(v),
  );
const fullDate = (v: string) =>
  new Intl.DateTimeFormat('ru-RU', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(v));
const nameOf = (r: Resume) => r.candidateName?.trim() || 'Имя не указано';
const statusLabel = (s: string) =>
  (
    ({
      READY: 'Готово к проверке',
      NO_TEXT: 'Нет текста',
      QUEUED: 'В очереди',
      RUNNING: 'В процессе',
      COMPLETED: 'Завершена',
      COMPLETED_WITH_ERRORS: 'Завершена с ошибками',
      FAILED: 'Ошибка',
      MATCHED: 'Подтверждено',
      NOT_MATCHED: 'Не соответствует',
      INSUFFICIENT_DATA: 'Недостаточно данных',
    }) as Record<string, string>
  )[s] || s;
const sourceLabel = (s: string) => (s === 'HH' ? 'HH' : 'Ручная загрузка');
function App() {
  const [showArchived, setShowArchived] = useState(false);
  const [vacancyFilter, setVacancyFilter] = useState('');
  const [checkStatusFilter, setCheckStatusFilter] = useState('');
  const [historyFrom, setHistoryFrom] = useState('');
  const [historyTo, setHistoryTo] = useState('');
  const [acceptedFrom, setAcceptedFrom] = useState('');
  const [acceptedTo, setAcceptedTo] = useState('');
  const [profile, setProfile] = useState<Profile | null>(null),
    [view, setView] = useState<View>('home'),
    [loading, setLoading] = useState(true),
    [toast, setToast] = useState(''),
    [accountOpen, setAccountOpen] = useState(false),
    [sidebar, setSidebar] = useState(false),
    [query, setQuery] = useState(''),
    [filterOpen, setFilterOpen] = useState(false),
    [sourceFilter, setSourceFilter] = useState(''),
    [statusFilter, setStatusFilter] = useState(''),
    [dateFrom, setDateFrom] = useState(''),
    [dateTo, setDateTo] = useState(''),
    [sort, setSort] = useState('createdAt'),
    [direction, setDirection] = useState<'asc' | 'desc'>('desc'),
    [page, setPage] = useState(0),
    [total, setTotal] = useState(0),
    [resumes, setResumes] = useState<Resume[]>([]),
    [vacancies, setVacancies] = useState<Vacancy[]>([]),
    [checks, setChecks] = useState<Run[]>([]),
    [accepted, setAccepted] = useState<AcceptedCandidate[]>([]),
    [selected, setSelected] = useState<number[]>([]),
    [jobId, setJobId] = useState<number | null>(null),
    [notifyEmail, setNotifyEmail] = useState(false),
    [activeRun, setActiveRun] = useState<Run | null>(null),
    [detailResume, setDetailResume] = useState<Resume | null>(null),
    [detailRun, setDetailRun] = useState<Run | null>(null),
    [editingJob, setEditingJob] = useState<Vacancy | null>(null),
    [modal, setModal] = useState<'job' | 'resume' | 'hh' | null>(null),
    [saving, setSaving] = useState(false);
  const notice = useCallback((m: string) => {
    setToast(m);
    window.setTimeout(() => setToast(''), 3600);
  }, []);
  const loadProfile = useCallback(async () => {
    try {
      const p = await api.me();
      setProfile(p);
    } catch {
      setProfile(null);
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    loadProfile();
    const unauthorized = () => {
      setActiveRun(null);
      setDetailRun(null);
      setSelected([]);
      setNotifyEmail(false);
      setJobId(null);
      setResumes([]);
      setChecks([]);
      setVacancies([]);
      setAccepted([]);
      setDetailResume(null);
      setModal(null);
      setProfile(null);
      setView('home');
    };
    window.addEventListener('hireville:unauthorized', unauthorized);
    return () => window.removeEventListener('hireville:unauthorized', unauthorized);
  }, [loadProfile]);
  const [pendingNames, setPendingNames] = useState<Map<number, number>>(new Map());
  const displayName = (r: Resume) =>
    !r.candidateName?.trim() && pendingNames.has(r.id)
      ? 'Распознавание имени…'
      : nameOf(r);

  useEffect(() => {
    if (!pendingNames.size) return;
    if (!profile) {
      setPendingNames(new Map());
      return;
    }

    let cancelled = false;
    const nextExpiry = Math.min(...pendingNames.values());
    const timeout = window.setTimeout(() => {
      setPendingNames((prev) => new Map([...prev].filter(([, end]) => end > Date.now())));
    }, Math.max(0, nextExpiry - Date.now()));

    // Read only newly uploaded resumes. Never overwrite a manually entered name.
    const timer = window.setTimeout(async () => {
      const names = new Map<number, string>();
      await Promise.all([...pendingNames.keys()].map(async (id) => {
        try {
          const name = (await api.resume(id))?.candidateName?.trim();
          if (name) names.set(id, name);
        } catch {
          // Retry transient failures until this upload expires.
        }
      }));
      if (cancelled) return;
      const fill = (r: Resume) => {
        const name = names.get(r.id);
        return name && !r.candidateName?.trim() ? { ...r, candidateName: name } : r;
      };
      if (names.size) {
        setResumes((rows) => rows.map(fill));
        setDetailResume((row) => row && fill(row));
      }
      setPendingNames((prev) => new Map([...prev].filter(([id]) => !names.has(id))));
    }, 2000);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
      window.clearTimeout(timeout);
    };
  }, [pendingNames, profile]);

  const loadData = useCallback(async () => {
    if (!profile) return;
    try {
      const [rs, vs, cs, as] = await Promise.all([
        api.resumes({ page: 0, size: 100 }),
        api.vacancies({ page: 0, size: 100 }),
        api.checks({ page: 0, size: 100 }),
        api.accepted({ page: 0, size: 100 }),
      ]);
      setResumes(rs.items);
      setVacancies(vs.items);
      setChecks(cs.items);
      setAccepted(as.items);
      setTotal(rs.total);
      if (!vs.items.some((v) => v.id === jobId && !v.archived)) {
        const v = vs.items.find((x) => !x.archived);
        setJobId(v?.id ?? null);
      }
    } catch (e) {
      notice((e as Error).message);
    }
  }, [profile, jobId, notice]);
  useEffect(() => {
    if (view === 'home') loadData();
  }, [loadData, view]);
  useEffect(() => {
    if (!profile) return;
    if (![activeRun, detailRun].some((r) => r && ['RUNNING', 'QUEUED'].includes(r.status))) return;
    const t = window.setInterval(async () => {
      try {
        if (detailRun && ['QUEUED', 'RUNNING'].includes(detailRun.status)) {
          const detail = await api.check(detailRun.id);
          setDetailRun((prev) => (prev?.id === detail.id ? detail : prev));
        }
        if (activeRun && ['QUEUED', 'RUNNING'].includes(activeRun.status)) {
          const latest = await api.check(activeRun.id);
          setActiveRun((prev) => (prev?.id === latest.id ? latest : prev));
          setChecks((rows) => rows.map((row) => (row.id === latest.id ? latest : row)));
        }
      } catch {}
    }, 2500);
    return () => window.clearInterval(t);
  }, [profile, activeRun, detailRun]);
  const refreshList = async () => {
    if (view === 'resumes') {
      const r = await api.resumes({
        page,
        size: 10,
        q: query,
        sort,
        direction,
        source: (sourceFilter as 'MANUAL' | 'HH') || undefined,
        status: (statusFilter as 'READY' | 'NO_TEXT') || undefined,
        dateFrom: dateFrom || undefined,
        dateTo: dateTo || undefined,
      });
      setResumes(r.items);
      setTotal(r.total);
    } else if (view === 'vacancies') {
      const v = await api.vacancies({
        page,
        size: 10,
        q: query,
        sort,
        direction,
        archived: showArchived,
      });
      const cards = await Promise.all(
        v.items.map(async (row) => (await api.vacancy(row.id)) ?? row),
      );
      setVacancies(cards);
      setTotal(v.total);
    } else if (view === 'history') {
      const r = await api.checks({
        page,
        size: 10,
        q: query,
        sort,
        direction,
        vacancyId: vacancyFilter ? Number(vacancyFilter) : undefined,
        status: checkStatusFilter || undefined,
        dateFrom: historyFrom || undefined,
        dateTo: historyTo || undefined,
      });
      setChecks(r.items);
      setTotal(r.total);
    } else if (view === 'accepted') {
      const r = await api.accepted({
        page,
        size: 10,
        q: query,
        sort,
        direction,
        vacancyId: vacancyFilter ? Number(vacancyFilter) : undefined,
        dateFrom: acceptedFrom || undefined,
        dateTo: acceptedTo || undefined,
      });
      setAccepted(r.items);
      setTotal(r.total);
    }
  };
  useEffect(() => {
    if (profile && ['resumes', 'vacancies', 'history', 'accepted'].includes(view))
      refreshList().catch((e) => notice(e.message));
  }, [
    profile,
    view,
    page,
    query,
    sort,
    direction,
    sourceFilter,
    statusFilter,
    dateFrom,
    dateTo,
    showArchived,
    vacancyFilter,
    checkStatusFilter,
    historyFrom,
    historyTo,
    acceptedFrom,
    acceptedTo,
  ]);
  const [currentJob, setCurrentJob] = useState<Vacancy | null>(null);
  useEffect(() => {
    let live = true;
    setCurrentJob(null);
    if (view === 'home' && jobId && profile) {
      api
        .vacancy(jobId)
        .then((job) => {
          if (live) setCurrentJob(job);
        })
        .catch((e) => notice(e.message));
    }
    return () => {
      live = false;
    };
  }, [view, jobId, profile, vacancies, notice]);
  const reload = () =>
    ['resumes', 'vacancies', 'history', 'accepted'].includes(view) ? refreshList() : loadData();
  const toggleSelect = (id: number) =>
    setSelected((old) =>
      old.includes(id)
        ? old.filter((x) => x !== id)
        : old.length >= 20
          ? old
          : resumes.find((r) => r.id === id)?.status === 'NO_TEXT'
            ? old
            : [...old, id],
    );
  const startCheck = async () => {
    if (!jobId || !selected.length) return;
    setSaving(true);
    try {
      const response = await api.createCheck(jobId, selected, notifyEmail);
      const run = await api.check(response.id);
      setActiveRun(run);
      setSelected([]);
      setView('home');
      notice('Проверка запущена');
      await reload();
    } catch (e) {
      notice((e as Error).message);
    } finally {
      setSaving(false);
    }
  };
  const accept = async (vacancyId: number, resumeId: number, yes: boolean) => {
    try {
      await api.setAccepted(vacancyId, resumeId, yes);
      notice(yes ? 'Кандидат принят' : 'Решение отменено');
      await reload();
      if (detailRun) setDetailRun(await api.check(detailRun.id));
      if (activeRun) setActiveRun(await api.check(activeRun.id));
    } catch (e) {
      notice((e as Error).message);
    }
  };
  const logout = async () => {
    await api.logout();
    setActiveRun(null);
    setDetailRun(null);
    setSelected([]);
    setJobId(null);
    setResumes([]);
    setChecks([]);
    setVacancies([]);
    setAccepted([]);
    setProfile(null);
    setNotifyEmail(false);
    setView('home');
    setAccountOpen(false);
  };
  const go = (v: View) => {
    setSort(v === 'vacancies' ? 'name' : v === 'accepted' ? 'acceptedAt' : 'createdAt');
    setDirection(v === 'vacancies' ? 'asc' : 'desc');
    setView(v);
    setPage(0);
    setQuery('');
    setSidebar(false);
    setAccountOpen(false);
    setFilterOpen(false);
  };

  if (loading)
    return (
      <div className="loading-screen">
        <div className="logo-mark">H</div>
        <span>Загружаем Hireville…</span>
      </div>
    );
  if (!profile)
    return (
      <Auth
        onDone={(p) => {
          setProfile(p);
          setView('home');
        }}
      />
    );
  const tableControls = (
    <div className="toolbar">
      <div className="searchbox">
        <Search size={17} />
        <input
          placeholder="Поиск по имени или названию"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setPage(0);
          }}
        />
      </div>
      <button
        className={'btn secondary ' + (filterOpen ? 'active' : '')}
        onClick={() => setFilterOpen(!filterOpen)}
      >
        <SlidersHorizontal size={16} /> Фильтры
      </button>
    </div>
  );
  const pagination = (
    <div className="pagination">
      <span>
        Показано {total ? Math.min(page * 10 + 1, total) : 0}–{Math.min((page + 1) * 10, total)} из{' '}
        {total}
      </span>
      <div>
        <button className="icon-btn" disabled={!page} onClick={() => setPage((p) => p - 1)}>
          <ArrowLeft size={16} />
        </button>
        <button
          className="icon-btn"
          disabled={(page + 1) * 10 >= total}
          onClick={() => setPage((p) => p + 1)}
        >
          <ArrowRight size={16} />
        </button>
      </div>
    </div>
  );
  const sortHead = (label: string, key: string) => (
    <button
      className="th-sort"
      onClick={() => {
        setPage(0);
        setSort(key);
        setDirection(sort === key && direction === 'asc' ? 'desc' : 'asc');
      }}
    >
      {label}
      {sort === key ? (
        direction === 'asc' ? (
          <ChevronUp size={13} />
        ) : (
          <ChevronDown size={13} />
        )
      ) : (
        <ArrowDown size={12} />
      )}
    </button>
  );
  const resultPanel = (run: Run) => (
    <RunPanel
      run={run}
      resumes={resumes}
      onAccept={accept}
      onOpenResume={async (id) => {
        const r = await api.resume(id);
        if (r) {
          setDetailResume(r);
          setDetailRun(null);
        }
      }}
      onRetry={async () => {
        try {
          await api.retryCheck(run.id);
          const next = await api.check(run.id);
          setActiveRun(next);
          if (detailRun?.id === run.id) setDetailRun(next);
          notice('Повторная проверка поставлена в очередь');
        } catch (e) {
          notice((e as Error).message);
        }
      }}
    />
  );
  return (
    <>
      <div className="app-shell">
        <aside className={'sidebar ' + (sidebar ? 'open' : '')}>
          <div className="brand">
            <div className="brand-icon">H</div>
            <span>hireville</span>
          </div>
          <nav>
            {nav.map((n) => (
              <button
                key={n.id}
                className={'nav-link ' + (view === n.id ? 'selected' : '')}
                onClick={() => go(n.id)}
              >
                <n.icon size={18} />
                {n.label}
                {n.id === 'accepted' && accepted.length > 0 && (
                  <span className="nav-count">{accepted.length}</span>
                )}
              </button>
            ))}
          </nav>
          <div className="sidebar-bottom">
            <button className="nav-link" onClick={() => go('profile')}>
              <User size={18} />
              Профиль
            </button>
            <button className="nav-link" onClick={() => go('settings')}>
              <Settings size={18} />
              Настройки
            </button>
          </div>
        </aside>
        <div className="main-column">
          <header className="topbar">
            <button className="mobile-menu icon-btn" onClick={() => setSidebar(!sidebar)}>
              <Menu size={19} />
            </button>
            <div className="breadcrumb">
              {nav.find((n) => n.id === view)?.label ||
                (view === 'profile' ? 'Профиль' : 'Настройки')}
            </div>
            <div className="account-wrap">
              <button className="account-btn" onClick={() => setAccountOpen(!accountOpen)}>
                <span className="avatar">
                  {profile.name
                    .split(' ')
                    .map((x) => x[0])
                    .slice(0, 2)
                    .join('')}
                </span>
                <span>{profile.name}</span>
                <ChevronDown size={15} />
              </button>
              {accountOpen && (
                <div className="account-menu">
                  <button onClick={() => go('profile')}>
                    <User size={15} />
                    Профиль
                  </button>
                  <button onClick={() => go('settings')}>
                    <Settings size={15} />
                    Настройки
                  </button>
                  <button className="danger-text" onClick={logout}>
                    <LogOut size={15} />
                    Выйти
                  </button>
                </div>
              )}
            </div>
          </header>
          <main className="content">
            {view === 'home' && (
              <>
                <PageHeading
                  title="Главная"
                  desc="Запустите проверку резюме по критериям выбранной вакансии."
                />
                <div className="home-grid">
                  <section className="panel check-launch">
                    <div className="panel-head">
                      <div>
                        <div className="eyebrow">НОВАЯ ПРОВЕРКА</div>
                        <h2>Подбор кандидатов</h2>
                        <p>Выберите вакансию и резюме для проверки.</p>
                      </div>
                      <div className="panel-icon">
                        <Activity size={21} />
                      </div>
                    </div>
                    <label className="field-label">Вакансия</label>
                    <select
                      className="input"
                      value={jobId ?? ''}
                      onChange={(e) => setJobId(Number(e.target.value))}
                    >
                      {vacancies
                        .filter((v) => !v.archived)
                        .map((v) => (
                          <option value={v.id} key={v.id}>
                            {v.name}
                          </option>
                        ))}
                    </select>
                    {currentJob && (
                      <div className="criteria-box">
                        <div className="criteria-title">
                          Критерии оценки <span>{currentJob.criteria.length}</span>
                        </div>
                        {currentJob.criteria.map((c, i) => (
                          <div className="criterion-line" key={c.id || i}>
                            <span>{i + 1}</span>
                            {c.text}
                          </div>
                        ))}
                        {!currentJob.criteria.length && (
                          <p className="muted">У вакансии пока нет критериев.</p>
                        )}
                      </div>
                    )}
                    <div className="resume-pick-head">
                      <div>
                        <b>Резюме для проверки</b>
                        <p>Выбрано {selected.length} из 20</p>
                      </div>
                      <button className="text-btn" onClick={() => go('resumes')}>
                        Все резюме <ArrowRight size={14} />
                      </button>
                    </div>
                    <div className="pick-list">
                      {resumes
                        .filter((r) => r.status === 'READY')
                        .slice(0, 100)
                        .map((r) => (
                          <label className="pick-row" key={r.id}>
                            <input
                              type="checkbox"
                              checked={selected.includes(r.id)}
                              onChange={() => toggleSelect(r.id)}
                            />
                            <span className="mini-avatar">
                              {nameOf(r)
                                .split(' ')
                                .map((x) => x[0])
                                .slice(0, 2)
                                .join('')}
                            </span>
                            <span className="pick-name">
                              {displayName(r)}
                              <small>{sourceLabel(r.source)}</small>
                            </span>
                            <span className="ready-dot">Готово</span>
                          </label>
                        ))}
                      {!resumes.some((r) => r.status === 'READY') && (
                        <Empty
                          title="Нет готовых резюме"
                          desc="Загрузите PDF или DOCX, чтобы начать проверку."
                        />
                      )}
                    </div>
                    <div className="launch-footer">
                      <label
                        className="check-option"
                        hidden={demoMode || profile.email.endsWith('@hireville.test')}
                        style={
                          demoMode || profile.email.endsWith('@hireville.test')
                            ? { display: 'none' }
                            : undefined
                        }
                      >
                        <input
                          type="checkbox"
                          checked={notifyEmail}
                          onChange={(e) => setNotifyEmail(e.target.checked)}
                        />
                        Уведомить меня по почте о завершении
                      </label>
                      <button
                        className="btn primary"
                        disabled={!selected.length || !jobId || saving}
                        onClick={startCheck}
                      >
                        <Activity size={16} />
                        {saving ? 'Запуск…' : `Запустить проверку · ${selected.length}`}
                      </button>
                    </div>
                  </section>
                  <section className="panel summary-panel">
                    <div className="panel-head">
                      <div>
                        <div className="eyebrow">ОБЗОР</div>
                        <h2>Ваш кабинет</h2>
                        <p>Текущее состояние рабочего пространства.</p>
                      </div>
                    </div>
                    <div className="stat-grid">
                      <Stat icon={<FileText />} label="Всего резюме" value={resumes.length} />
                      <Stat
                        icon={<BriefcaseBusiness />}
                        label="Активные вакансии"
                        value={vacancies.filter((v) => !v.archived).length}
                      />
                      <Stat icon={<Users />} label="Принятые кандидаты" value={accepted.length} />
                      <Stat icon={<History />} label="Проверки" value={checks.length} />
                    </div>
                    <div className="recent-title">
                      Последние проверки{' '}
                      <button className="text-btn" onClick={() => go('history')}>
                        Вся история <ArrowRight size={14} />
                      </button>
                    </div>
                    {checks.slice(0, 4).map((c) => (
                      <button
                        className="recent-run"
                        key={c.id}
                        onClick={async () => setDetailRun(await api.check(c.id))}
                      >
                        <span className="recent-icon">
                          <Clock3 size={16} />
                        </span>
                        <span>
                          <b>{c.vacancyName}</b>
                          <small>
                            {fmt(c.createdAt)} · {c.resumeCount} резюме
                          </small>
                        </span>
                        <Status value={c.status} />
                        <ArrowRight size={15} />
                      </button>
                    ))}
                    {!checks.length && (
                      <Empty
                        title="Проверок пока нет"
                        desc="Запустите первую проверку, чтобы увидеть результаты здесь."
                      />
                    )}
                  </section>
                </div>
                {activeRun && (
                  <section className="panel result-home">
                    <div className="panel-head">
                      <div>
                        <div className="eyebrow">РЕЗУЛЬТАТ ПРОВЕРКИ</div>
                        <h2>{activeRun.vacancyName}</h2>
                        <p>{fullDate(activeRun.createdAt)}</p>
                      </div>
                      <Status value={activeRun.status} />
                    </div>
                    {resultPanel(activeRun)}
                  </section>
                )}
              </>
            )}
            {view === 'resumes' && (
              <>
                <PageHeading
                  title="Резюме"
                  desc="Все загруженные резюме и отклики кандидатов."
                  actions={
                    <>
                      <button className="btn secondary" onClick={() => setModal('hh')}>
                        <Download size={16} />
                        Импорт HH
                      </button>
                      <button
                        className="btn primary"
                        disabled={demoMode}
                        title={
                          demoMode ? 'Для чтения файлов запустите серверную версию' : undefined
                        }
                        onClick={() => document.getElementById('file-upload')?.click()}
                      >
                        <Upload size={16} />
                        Загрузить резюме
                      </button>
                      <input
                        id="file-upload"
                        type="file"
                        accept=".pdf,.docx"
                        multiple
                        hidden
                        onChange={async (e) => {
                          const f = Array.from(e.target.files || []);
                          if (!f.length) return;
                          try {
                            const r = await api.upload(f);
                            const end = Date.now() + 30000;
                            setPendingNames((prev) => {
                              const next = new Map(prev);
                              for (const item of r.items) {
                                if (item.resumeId != null && item.status === 'READY')
                                  next.set(item.resumeId, end);
                              }
                              return next;
                            });
                            const ok = r.items.filter((x) => x.resumeId).length;
                            notice(
                              `Обработано файлов: ${r.items.length}. Добавлено: ${ok}. Ошибок: ${r.items.length - ok}.`,
                            );
                            await reload();
                          } catch (err) {
                            notice((err as Error).message);
                          }
                          e.target.value = '';
                        }}
                      />
                    </>
                  }
                />
                {tableControls}
                {filterOpen && (
                  <div className="filter-panel">
                    <label>
                      Источник
                      <select
                        className="input"
                        value={sourceFilter}
                        onChange={(e) => setSourceFilter(e.target.value)}
                      >
                        <option value="">Все источники</option>
                        <option value="MANUAL">Ручная загрузка</option>
                        <option value="HH">HH</option>
                      </select>
                    </label>
                    <label>
                      Статус
                      <select
                        className="input"
                        value={statusFilter}
                        onChange={(e) => setStatusFilter(e.target.value)}
                      >
                        <option value="">Все статусы</option>
                        <option value="READY">Готово</option>
                        <option value="NO_TEXT">Нет текста</option>
                      </select>
                    </label>
                    <label>
                      Добавлено с
                      <input
                        className="input"
                        type="date"
                        value={dateFrom}
                        onChange={(e) => setDateFrom(e.target.value)}
                      />
                    </label>
                    <label>
                      по
                      <input
                        className="input"
                        type="date"
                        value={dateTo}
                        onChange={(e) => setDateTo(e.target.value)}
                      />
                    </label>
                    <button
                      className="text-btn"
                      onClick={() => {
                        setSourceFilter('');
                        setStatusFilter('');
                        setDateFrom('');
                        setDateTo('');
                      }}
                    >
                      Сбросить
                    </button>
                  </div>
                )}
                <div className="panel table-panel">
                  <div className="table-scroll">
                    <table>
                      <thead>
                        <tr>
                          <th>{sortHead('Кандидат', 'candidateName')}</th>
                          <th>{sortHead('Источник', 'source')}</th>
                          <th>{sortHead('Дата добавления', 'createdAt')}</th>
                          <th>{sortHead('Статус чтения', 'status')}</th>
                          <th></th>
                        </tr>
                      </thead>
                      <tbody>
                        {resumes.map((r) => (
                          <tr key={r.id}>
                            <td>
                              <button
                                className="candidate-cell"
                                onClick={async () => {
                                  const x = await api.resume(r.id);
                                  setDetailResume(x);
                                }}
                              >
                                <span className="mini-avatar">
                                  {nameOf(r)
                                    .split(' ')
                                    .map((x) => x[0])
                                    .slice(0, 2)
                                    .join('')}
                                </span>
                                <b>{displayName(r)}</b>
                              </button>
                            </td>
                            <td>
                              <Source value={r.source} />
                            </td>
                            <td>{fmt(r.createdAt)}</td>
                            <td>
                              <Status value={r.status} />
                            </td>
                            <td>
                              <button
                                className="icon-btn"
                                title="Открыть резюме"
                                onClick={async () => setDetailResume(await api.resume(r.id))}
                              >
                                <ArrowRight size={16} />
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                    {!resumes.length && (
                      <Empty
                        title="Резюме не найдены"
                        desc="Измените параметры поиска или загрузите первый файл."
                      />
                    )}
                  </div>
                  {pagination}
                </div>
              </>
            )}
            {view === 'vacancies' && (
              <>
                <PageHeading
                  title="Вакансии"
                  desc="Создавайте вакансии и управляйте требованиями к кандидатам."
                  actions={
                    <button
                      className="btn primary"
                      onClick={() => {
                        setEditingJob(null);
                        setModal('job');
                      }}
                    >
                      <Plus size={16} />
                      Создать вакансию
                    </button>
                  }
                />
                <div className="tabs">
                  <button
                    className={!showArchived ? 'active' : ''}
                    onClick={() => {
                      setShowArchived(false);
                      setPage(0);
                    }}
                  >
                    Активные
                  </button>
                  <button
                    className={showArchived ? 'active' : ''}
                    onClick={() => {
                      setShowArchived(true);
                      setPage(0);
                    }}
                  >
                    Архив
                  </button>
                </div>
                {tableControls}
                <div className="job-grid">
                  {vacancies.map((v) => (
                    <article className="panel job-card" key={v.id}>
                      <div className="job-card-top">
                        <div className="job-icon">
                          <BriefcaseBusiness size={19} />
                        </div>
                        <button
                          className="icon-btn"
                          onClick={() => {
                            setEditingJob(v);
                            setModal('job');
                          }}
                        >
                          <MoreHorizontal size={18} />
                        </button>
                      </div>
                      <h3>{v.name}</h3>
                      <p>
                        {v.criteria.length}{' '}
                        {v.criteria.length === 1
                          ? 'критерий'
                          : v.criteria.length < 5
                            ? 'критерия'
                            : 'критериев'}{' '}
                        оценки
                      </p>
                      <div className="job-criteria">
                        {v.criteria.slice(0, 3).map((c, i) => (
                          <span key={c.id || i}>{c.text}</span>
                        ))}
                        {v.criteria.length > 3 && <small>+ ещё {v.criteria.length - 3}</small>}
                      </div>
                      <div className="job-actions">
                        <button
                          className="btn secondary small"
                          onClick={() => {
                            setEditingJob(v);
                            setModal('job');
                          }}
                        >
                          Редактировать
                        </button>
                        <button
                          className="text-btn"
                          onClick={async () => {
                            await api.archiveVacancy(v.id, !v.archived);
                            notice(
                              v.archived ? 'Вакансия восстановлена' : 'Вакансия перемещена в архив',
                            );
                            await reload();
                          }}
                        >
                          {v.archived ? 'Восстановить' : 'В архив'}
                        </button>
                      </div>
                    </article>
                  ))}
                  {!vacancies.length && (
                    <Empty
                      title={showArchived ? 'Архив пуст' : 'Пока нет вакансий'}
                      desc="Создайте вакансию и добавьте критерии оценки."
                    />
                  )}
                </div>
                {pagination}
              </>
            )}
            {view === 'accepted' && (
              <>
                <PageHeading
                  title="Принятые кандидаты"
                  desc="Кандидаты, которых вы отметили как принятых по конкретным вакансиям."
                />
                {tableControls}
                {filterOpen && (
                  <div className="filter-panel">
                    <label>
                      Вакансия
                      <select
                        className="input"
                        value={vacancyFilter}
                        onChange={(e) => setVacancyFilter(e.target.value)}
                      >
                        <option value="">Все вакансии</option>
                        {vacancies.map((v) => (
                          <option key={v.id} value={v.id}>
                            {v.name}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label>
                      Решение с
                      <input
                        className="input"
                        type="date"
                        value={acceptedFrom}
                        onChange={(e) => setAcceptedFrom(e.target.value)}
                      />
                    </label>
                    <label>
                      по
                      <input
                        className="input"
                        type="date"
                        value={acceptedTo}
                        onChange={(e) => setAcceptedTo(e.target.value)}
                      />
                    </label>
                    <button
                      className="text-btn"
                      onClick={() => {
                        setVacancyFilter('');
                        setAcceptedFrom('');
                        setAcceptedTo('');
                      }}
                    >
                      Сбросить
                    </button>
                  </div>
                )}
                <div className="panel table-panel">
                  <div className="table-scroll">
                    <table>
                      <thead>
                        <tr>
                          <th>{sortHead('Кандидат', 'candidateName')}</th>
                          <th>{sortHead('Вакансия', 'vacancyName')}</th>
                          <th>{sortHead('Дата решения', 'acceptedAt')}</th>
                          <th></th>
                        </tr>
                      </thead>
                      <tbody>
                        {accepted.map((a) => (
                          <tr key={`${a.vacancyId}-${a.resumeId}`}>
                            <td>
                              <b>{a.candidateName || 'Имя не указано'}</b>
                            </td>
                            <td>{a.vacancyName}</td>
                            <td>{fmt(a.acceptedAt)}</td>
                            <td>
                              <div className="row-actions">
                                <button
                                  className="text-btn"
                                  onClick={async () => {
                                    const r = await api.resume(a.resumeId);
                                    setDetailResume(r);
                                  }}
                                >
                                  Резюме
                                </button>
                                <button
                                  className="text-btn danger-text"
                                  onClick={() => accept(a.vacancyId, a.resumeId, false)}
                                >
                                  Отменить
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                    {!accepted.length && (
                      <Empty
                        title="Пока нет принятых кандидатов"
                        desc="Отмечайте подходящих кандидатов в результатах проверки."
                      />
                    )}
                  </div>
                  {pagination}
                </div>
              </>
            )}
            {view === 'history' && (
              <>
                <PageHeading
                  title="История проверок"
                  desc="Все запуски анализа резюме и их результаты."
                />
                <div className="toolbar">
                  <div className="searchbox">
                    <Search size={17} />
                    <input
                      placeholder="Поиск по вакансии"
                      value={query}
                      onChange={(e) => setQuery(e.target.value)}
                    />
                  </div>
                  <button className="btn secondary" onClick={() => setFilterOpen(!filterOpen)}>
                    <Filter size={16} />
                    Фильтры
                  </button>
                </div>
                {filterOpen && (
                  <div className="filter-panel">
                    <label>
                      Вакансия
                      <select
                        className="input"
                        value={vacancyFilter}
                        onChange={(e) => setVacancyFilter(e.target.value)}
                      >
                        <option value="">Все вакансии</option>
                        {vacancies.map((v) => (
                          <option key={v.id} value={v.id}>
                            {v.name}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label>
                      Статус
                      <select
                        className="input"
                        value={checkStatusFilter}
                        onChange={(e) => setCheckStatusFilter(e.target.value)}
                      >
                        <option value="">Все статусы</option>
                        <option value="QUEUED">В очереди</option>
                        <option value="RUNNING">В процессе</option>
                        <option value="COMPLETED">Завершена</option>
                        <option value="COMPLETED_WITH_ERRORS">С ошибками</option>
                        <option value="FAILED">Ошибка</option>
                      </select>
                    </label>
                    <label>
                      Запуск с
                      <input
                        className="input"
                        type="date"
                        value={historyFrom}
                        onChange={(e) => setHistoryFrom(e.target.value)}
                      />
                    </label>
                    <label>
                      по
                      <input
                        className="input"
                        type="date"
                        value={historyTo}
                        onChange={(e) => setHistoryTo(e.target.value)}
                      />
                    </label>
                    <button
                      className="text-btn"
                      onClick={() => {
                        setVacancyFilter('');
                        setCheckStatusFilter('');
                        setHistoryFrom('');
                        setHistoryTo('');
                      }}
                    >
                      Сбросить
                    </button>
                  </div>
                )}
                <div className="panel table-panel">
                  <div className="table-scroll">
                    <table>
                      <thead>
                        <tr>
                          <th>{sortHead('Вакансия', 'vacancyName')}</th>
                          <th>{sortHead('Дата запуска', 'createdAt')}</th>
                          <th>{sortHead('Резюме', 'resumeCount')}</th>
                          <th>{sortHead('Критерии', 'criteriaCount')}</th>
                          <th>{sortHead('Статус', 'status')}</th>
                          <th></th>
                        </tr>
                      </thead>
                      <tbody>
                        {checks.map((c) => (
                          <tr key={c.id}>
                            <td>
                              <b>{c.vacancyName}</b>
                            </td>
                            <td>{fmt(c.createdAt)}</td>
                            <td>{c.resumeCount}</td>
                            <td>{c.criteriaCount}</td>
                            <td>
                              <Status value={c.status} />
                            </td>
                            <td>
                              <div className="row-actions">
                                <button
                                  className="text-btn"
                                  onClick={async () => setDetailRun(await api.check(c.id))}
                                >
                                  Открыть
                                </button>
                                <button
                                  className="icon-btn danger-text"
                                  title="Удалить запуск"
                                  onClick={async () => {
                                    if (confirm('Удалить завершённую проверку?')) {
                                      try {
                                        await api.deleteCheck(c.id);
                                        if (activeRun?.id === c.id) setActiveRun(null);
                                        await reload();
                                        notice('Проверка удалена');
                                      } catch (e) {
                                        notice((e as Error).message);
                                      }
                                    }
                                  }}
                                >
                                  <Trash2 size={15} />
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                    {!checks.length && (
                      <Empty
                        title="История пока пуста"
                        desc="Запущенные проверки будут отображаться здесь."
                      />
                    )}
                  </div>
                  {pagination}
                </div>
              </>
            )}
            {view === 'profile' && (
              <>
                <PageHeading title="Профиль" desc="Информация вашей учётной записи." />
                <section className="panel form-panel">
                  <div className="form-avatar">
                    {profile.name
                      .split(' ')
                      .map((x) => x[0])
                      .slice(0, 2)
                      .join('')}
                  </div>
                  <ProfileForm
                    profile={profile}
                    onSave={async (p) => {
                      try {
                        const x = await api.updateProfile(p);
                        setProfile(x);
                        notice('Профиль обновлён');
                      } catch (e) {
                        notice((e as Error).message);
                      }
                    }}
                  />
                </section>
              </>
            )}
            {view === 'settings' && (
              <>
                <PageHeading title="Настройки" desc="Безопасность и параметры учётной записи." />
                <section className="panel form-panel">
                  <h2>Изменение пароля</h2>
                  {profile.email === 'admin@hireville.test' || demoMode ? (
                    <p>У учебной учётной записи постоянные данные для входа.</p>
                  ) : (
                    <PasswordForm
                      onSave={async (a, b) => {
                        try {
                          await api.changePassword(a, b);
                          notice('Пароль изменён');
                        } catch (e) {
                          notice((e as Error).message);
                        }
                      }}
                    />
                  )}
                </section>
              </>
            )}
          </main>
          <footer className="footer">
            <span>© 2026 Hireville</span>
            <span>Кабинет рекрутёра</span>
          </footer>
        </div>
      </div>
      {modal === 'job' && (
        <JobModal
          job={editingJob}
          onClose={() => setModal(null)}
          onSave={async (name, criteria) => {
            try {
              const saved = await api.saveVacancy(editingJob?.id || null, name, criteria);
              if (!saved.archived) setJobId(saved.id);
              setModal(null);
              await reload();
              notice(editingJob ? 'Вакансия обновлена' : 'Вакансия создана');
            } catch (e) {
              notice((e as Error).message);
            }
          }}
        />
      )}
      {modal === 'hh' && (
        <HhModal
          onClose={() => setModal(null)}
          canMail={!demoMode && profile.email !== 'admin@hireville.test'}
          onImport={async (url, daily, mail) => {
            try {
              const count = await api.importVacancy(url, daily, mail);
              await reload();
              notice(count ? 'Добавлено откликов HH: ' + count : 'Новых откликов нет');
              setModal(null);
            } catch (e) {
              notice((e as Error).message);
            }
          }}
        />
      )}
      {detailResume && (
        <ResumeModal
          key={detailResume.id}
          resume={detailResume}
          onClose={() => setDetailResume(null)}
          onSave={async (n) => {
            await api.updateResume(detailResume.id, n);
            setDetailResume(await api.resume(detailResume.id));
            await reload();
            notice('Имя кандидата обновлено');
          }}
          onDelete={async () => {
            if (confirm('Удалить это резюме?')) {
              await api.deleteResume(detailResume.id);
              setDetailResume(null);
              await reload();
              notice('Резюме удалено');
            }
          }}
        />
      )}
      {detailRun && (
        <div
          className="modal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) setDetailRun(null);
          }}
        >
          <div className="modal large-modal">
            <div className="modal-head">
              <div>
                <span className="eyebrow">ИСТОРИЯ ПРОВЕРОК</span>
                <h2>{detailRun.vacancyName}</h2>
                <p>{fullDate(detailRun.createdAt)}</p>
              </div>
              <button className="icon-btn" onClick={() => setDetailRun(null)}>
                <X />
              </button>
            </div>
            {resultPanel(detailRun)}
          </div>
        </div>
      )}
      {toast && (
        <div className="toast">
          <CheckCircle2 size={17} />
          {toast}
        </div>
      )}
    </>
  );
}
function PageHeading({
  title,
  desc,
  actions,
}: {
  title: string;
  desc: string;
  actions?: ReactNode;
}) {
  return (
    <div className="page-heading">
      <div>
        <h1>{title}</h1>
        <p>{desc}</p>
      </div>
      <div className="heading-actions">{actions}</div>
    </div>
  );
}
function Stat({ icon, label, value }: { icon: ReactNode; label: string; value: number }) {
  return (
    <div className="stat">
      <span className="stat-icon">{icon}</span>
      <b>{value}</b>
      <small>{label}</small>
    </div>
  );
}
function Status({ value }: { value: string }) {
  const tone = ['READY', 'COMPLETED', 'MATCHED'].includes(value)
    ? 'green'
    : ['NO_TEXT', 'INSUFFICIENT_DATA', 'COMPLETED_WITH_ERRORS', 'QUEUED'].includes(value)
      ? 'amber'
      : ['FAILED', 'NOT_MATCHED'].includes(value)
        ? 'red'
        : 'blue';
  return (
    <span className={'status ' + tone}>
      <i />
      {statusLabel(value)}
    </span>
  );
}
function Source({ value }: { value: string }) {
  return <span className={'source ' + (value === 'HH' ? 'hh' : '')}>{sourceLabel(value)}</span>;
}
function Empty({ title, desc }: { title: string; desc: string }) {
  return (
    <div className="empty-state">
      <div className="empty-icon">
        <FileText size={21} />
      </div>
      <b>{title}</b>
      <span>{desc}</span>
    </div>
  );
}
function Auth({ onDone }: { onDone: (p: Profile) => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login'),
    [name, setName] = useState(''),
    [email, setEmail] = useState(''),
    [password, setPassword] = useState(''),
    [busy, setBusy] = useState(false),
    [show, setShow] = useState(false),
    [error, setError] = useState('');
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const p =
        mode === 'login'
          ? await api.login(email, password)
          : await api.register(name, email, password);
      onDone(p);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="auth-page">
      <div className="auth-orbit one" />
      <div className="auth-orbit two" />
      <div className="auth-wrap">
        <div className="auth-brand">
          <div className="brand-icon big">H</div>
          <div className="auth-word">hireville</div>
          <p>Интеллектуальный подбор персонала</p>
        </div>
        <form className="auth-card" onSubmit={submit}>
          {!demoMode && (
            <div className="auth-tabs">
              <button
                type="button"
                className={mode === 'login' ? 'active' : ''}
                onClick={() => setMode('login')}
              >
                Вход
              </button>
              <button
                type="button"
                className={mode === 'register' ? 'active' : ''}
                onClick={() => setMode('register')}
              >
                Регистрация
              </button>
            </div>
          )}
          <div className="auth-inner">
            <h1>{mode === 'login' ? 'С возвращением' : 'Создать аккаунт'}</h1>
            <p>
              {mode === 'login'
                ? 'Введите логин и пароль.'
                : 'Зарегистрируйтесь, чтобы начать работу.'}
            </p>
            {mode === 'register' && (
              <label>
                Имя и фамилия
                <input
                  className="input"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  required
                  placeholder="Анна Ким"
                />
              </label>
            )}
            <label>
              {mode === 'login' ? 'Логин или почта' : 'Электронная почта'}
              <input
                className="input"
                type={mode === 'login' ? 'text' : 'email'}
                autoComplete="username"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                placeholder={mode === 'login' ? 'Логин или почта' : 'name@company.com'}
              />
            </label>
            <label>
              Пароль
              <div className="password-input">
                <input
                  className="input"
                  type={show ? 'text' : 'password'}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  minLength={mode === 'register' ? 8 : 1}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                  placeholder="Введите пароль"
                />
                <button type="button" onClick={() => setShow(!show)}>
                  {show ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </div>
            </label>
            {error && (
              <div className="form-error">
                <AlertCircle size={15} />
                {error}
              </div>
            )}
            <button className="btn primary auth-submit" disabled={busy}>
              {busy ? 'Подождите…' : mode === 'login' ? 'Войти в аккаунт' : 'Создать аккаунт'}
            </button>
          </div>
        </form>
        <div className="auth-foot">© 2026 Hireville</div>
      </div>
    </div>
  );
}
function RunPanel({
  run,
  resumes,
  onAccept,
  onOpenResume,
  onRetry,
}: {
  run: Run;
  resumes: Resume[];
  onAccept: (v: number, r: number, y: boolean) => void;
  onOpenResume: (id: number) => void;
  onRetry: () => void;
}) {
  const [expanded, setExpanded] = useState<number | null>(null);
  const done = run.progress ? run.progress.completed + run.progress.failed : run.results.length,
    total = run.progress?.total || run.resumeCount,
    percent = total ? Math.round((done / total) * 100) : 0;
  return (
    <div className="run-panel">
      <div className="progress-wrap">
        <div className="progress-copy">
          <b>{statusLabel(run.status)}</b>
          <span>
            {done} из {total} резюме обработано
          </span>
        </div>
        <div className="progress-track">
          <span style={{ width: `${percent}%` }} />
        </div>
      </div>
      <div className="result-table-wrap">
        <table className="result-table">
          <thead>
            <tr>
              <th>Кандидат</th>
              <th>Место</th>
              <th>Подтверждено</th>
              <th>Недостаточно данных</th>
              <th>Не соответствует</th>
              <th>Решение</th>
            </tr>
          </thead>
          <tbody>
            {run.results.map((r) => (
              <Fragment key={r.resumeId}>
                <tr>
                  <td>
                    <button className="link-btn" onClick={() => onOpenResume(r.resumeId)}>
                      {r.candidateName || 'Имя не указано'}
                    </button>
                  </td>
                  <td>{r.rank ?? '—'}</td>
                  <td>
                    <span className="count-green">{r.matchedCount}</span>
                  </td>
                  <td>{r.insufficientDataCount}</td>
                  <td>{r.notMatchedCount}</td>
                  <td>
                    {['QUEUED', 'RUNNING'].includes(r.status) ? (
                      <Status value={r.status} />
                    ) : r.status === 'FAILED' ? (
                      <span className="status red">{r.errorCode || 'Ошибка'}</span>
                    ) : (
                      <button
                        className={'btn small ' + (r.accepted ? 'success' : 'secondary')}
                        onClick={() => onAccept(run.vacancyId, r.resumeId, !r.accepted)}
                      >
                        {r.accepted ? 'Принят' : 'Принять'}
                      </button>
                    )}
                  </td>
                </tr>
                <tr className="criteria-toggle" key={`${r.resumeId}-more`}>
                  <td colSpan={6}>
                    <button
                      onClick={() => setExpanded(expanded === r.resumeId ? null : r.resumeId)}
                    >
                      {expanded === r.resumeId ? 'Скрыть детали' : 'Показать анализ по критериям'}
                      {expanded === r.resumeId ? (
                        <ChevronUp size={14} />
                      ) : (
                        <ChevronDown size={14} />
                      )}
                    </button>
                    {expanded === r.resumeId && (
                      <div className="criterion-results">
                        {r.criterionResults?.map((cr, i) => (
                          <div className="criterion-result" key={cr.criterionId}>
                            <div>
                              <b>
                                {run.criteria.find((c) => c.id === cr.criterionId)?.text ||
                                  `Критерий ${i + 1}`}
                              </b>
                              <Status value={cr.status} />
                            </div>
                            <p>{cr.explanation}</p>
                            {cr.quote && <blockquote>«{cr.quote}»</blockquote>}
                          </div>
                        ))}
                      </div>
                    )}
                  </td>
                </tr>
              </Fragment>
            ))}
            {!run.results.length && (
              <tr>
                <td colSpan={6} className="muted-cell">
                  Ожидаем результаты анализа…
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {['COMPLETED_WITH_ERRORS', 'FAILED'].includes(run.status) && (
        <div className="retry-row">
          <span>Часть резюме не удалось обработать.</span>
          <button className="btn secondary small" onClick={onRetry}>
            <RefreshCw size={14} />
            Повторить ошибки
          </button>
        </div>
      )}
    </div>
  );
}
function JobModal({
  job,
  onClose,
  onSave,
}: {
  job: Vacancy | null;
  onClose: () => void;
  onSave: (n: string, c: string[]) => void;
}) {
  const [name, setName] = useState(job?.name || ''),
    [criteria, setCriteria] = useState(job?.criteria.map((c) => c.text) || ['']);
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <form
        className="modal"
        onSubmit={(e) => {
          e.preventDefault();
          onSave(
            name,
            criteria.filter((c) => c.trim()),
          );
        }}
      >
        <div className="modal-head">
          <div>
            <span className="eyebrow">УПРАВЛЕНИЕ ВАКАНСИЯМИ</span>
            <h2>{job ? 'Редактировать вакансию' : 'Новая вакансия'}</h2>
            <p>Укажите название и условия для оценки кандидатов.</p>
          </div>
          <button type="button" className="icon-btn" onClick={onClose}>
            <X />
          </button>
        </div>
        <label className="field-label">
          Название вакансии
          <input
            className="input"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
            placeholder="Например, Java-разработчик"
          />
        </label>
        <div className="criteria-edit-head">
          <b>Критерии оценки</b>
          <button type="button" className="text-btn" onClick={() => setCriteria((x) => [...x, ''])}>
            <Plus size={14} />
            Добавить критерий
          </button>
        </div>
        {criteria.map((c, i) => (
          <div className="criteria-edit" key={i}>
            <span>{i + 1}</span>
            <input
              className="input"
              value={c}
              onChange={(e) => setCriteria((x) => x.map((v, j) => (j === i ? e.target.value : v)))}
              placeholder="Опишите требование"
            />
            <button
              type="button"
              className="icon-btn danger-text"
              disabled={criteria.length === 1}
              onClick={() => setCriteria((x) => x.filter((_, j) => j !== i))}
            >
              <Trash2 size={16} />
            </button>
          </div>
        ))}
        <div className="modal-actions">
          <button type="button" className="btn secondary" onClick={onClose}>
            Отмена
          </button>
          <button
            className="btn primary"
            disabled={!name.trim() || !criteria.some((c) => c.trim())}
          >
            Сохранить вакансию
          </button>
        </div>
      </form>
    </div>
  );
}
function ResumeModal({
  resume,
  onClose,
  onSave,
  onDelete,
}: {
  resume: Resume;
  onClose: () => void;
  onSave: (n: string) => void;
  onDelete: () => void;
}) {
  const [draft, setName] = useState<string | null>(null);
  const name = draft ?? resume.candidateName ?? '';
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal">
        <div className="modal-head">
          <div>
            <span className="eyebrow">КАРТОЧКА РЕЗЮМЕ</span>
            <h2>{nameOf(resume)}</h2>
            <p>
              {sourceLabel(resume.source)} · {fmt(resume.createdAt)}
            </p>
          </div>
          <button className="icon-btn" onClick={onClose}>
            <X />
          </button>
        </div>
        <label className="field-label">
          Имя кандидата
          <input
            className="input"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Имя не указано"
          />
        </label>
        <div className="resume-text-box">
          <b>Текст резюме</b>
          {resume.resumeText ? (
            <p>{resume.resumeText}</p>
          ) : (
            <p className="muted">Текст не извлечён. Для этого файла анализ недоступен.</p>
          )}
        </div>
        <div className="modal-actions spread">
          <button className="text-btn danger-text" onClick={onDelete}>
            <Trash2 size={15} />
            Удалить резюме
          </button>
          <div>
            <button className="btn secondary" onClick={onClose}>
              Закрыть
            </button>
            <button className="btn primary" disabled={!name.trim()} onClick={() => onSave(name)}>
              Сохранить
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
function HhModal({
  canMail,
  onClose,
  onImport,
}: {
  onClose: () => void;
  canMail: boolean;
  onImport: (url: string, daily: boolean, mail: boolean) => void;
}) {
  const [url, setUrl] = useState(''),
    [daily, setDaily] = useState(false),
    [mail, setMail] = useState(false);
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <form
        className="modal"
        onSubmit={(e) => {
          e.preventDefault();
          onImport(url, daily, mail);
        }}
      >
        <div className="modal-head">
          <div>
            <span className="eyebrow">ИНТЕГРАЦИЯ HH</span>
            <h2>Источник откликов</h2>
            <p>Настройте импорт резюме из вакансии.</p>
          </div>
          <button type="button" className="icon-btn" onClick={onClose}>
            <X />
          </button>
        </div>
        <label className="field-label">
          Ссылка на вакансию HH
          <input
            className="input"
            type="url"
            required
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="https://hh.ru/vacancy/..."
          />
        </label>
        <label className="check-option">
          <input
            disabled={demoMode}
            type="checkbox"
            checked={daily}
            onChange={(e) => setDaily(e.target.checked)}
          />
          Ежедневный импорт
        </label>
        <label className="check-option">
          <input
            disabled={!canMail}
            type="checkbox"
            checked={mail}
            onChange={(e) => setMail(e.target.checked)}
          />
          Уведомлять о новых откликах
        </label>
        <div className="modal-actions">
          <button type="button" className="btn secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn primary">Подключить источник</button>
        </div>
      </form>
    </div>
  );
}
function ProfileForm({
  profile,
  onSave,
}: {
  profile: Profile;
  onSave: (p: { name: string; email: string }) => void;
}) {
  const [name, setName] = useState(profile.name),
    [email, setEmail] = useState(profile.email);
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        onSave({ name, email });
      }}
      className="form-stack"
    >
      <label>
        Имя и фамилия
        <input className="input" value={name} onChange={(e) => setName(e.target.value)} required />
      </label>
      <label>
        Электронная почта
        <input
          className="input"
          type="email"
          readOnly={profile.email === 'admin@hireville.test' || demoMode}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
      </label>
      <button className="btn primary">Сохранить изменения</button>
    </form>
  );
}
function PasswordForm({ onSave }: { onSave: (a: string, b: string) => void }) {
  const [current, setCurrent] = useState(''),
    [next, setNext] = useState(''),
    [repeat, setRepeat] = useState('');
  return (
    <form
      className="form-stack"
      onSubmit={(e) => {
        e.preventDefault();
        if (next !== repeat) {
          alert('Пароли не совпадают');
          return;
        }
        onSave(current, next);
        setCurrent('');
        setNext('');
        setRepeat('');
      }}
    >
      <label>
        Текущий пароль
        <input
          className="input"
          type="password"
          value={current}
          onChange={(e) => setCurrent(e.target.value)}
          required
        />
      </label>
      <label>
        Новый пароль
        <input
          className="input"
          type="password"
          minLength={8}
          value={next}
          onChange={(e) => setNext(e.target.value)}
          required
        />
      </label>
      <label>
        Повторите новый пароль
        <input
          className="input"
          type="password"
          minLength={8}
          value={repeat}
          onChange={(e) => setRepeat(e.target.value)}
          required
        />
      </label>
      <button className="btn primary">Изменить пароль</button>
    </form>
  );
}
export default App;
