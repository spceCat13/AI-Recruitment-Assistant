import type {
  AcceptedCandidate,
  Check,
  CheckStatus,
  Page,
  Profile,
  Resume,
  ResumeStatus,
  Source,
  Vacancy,
} from './types';
const BASE = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');
const DEMO = import.meta.env.VITE_DEMO_MODE === 'true';
let csrf: { headerName: string; token: string } | null = null;
const storageKey = 'hireville-showcase-v2';
type State = {
  profile: Profile | null;
  resumes: Resume[];
  vacancies: Vacancy[];
  checks: Check[];
  accepted: AcceptedCandidate[];
  nextId: number;
  imported?: string[];
};
const initial: State = {
  profile: null,
  resumes: [
    {
      id: 1,
      candidateName: 'Анна Соколова',
      source: 'MANUAL',
      status: 'READY',
      createdAt: new Date().toISOString(),
      resumeText:
        'Три года разрабатывала сервисы на Java. Создавала REST API на Spring Boot. Оптимизировала запросы в PostgreSQL.',
    },
    {
      id: 2,
      candidateName: 'Данияр Юсупов',
      source: 'MANUAL',
      status: 'READY',
      createdAt: new Date().toISOString(),
      resumeText:
        'Один год программировал на Java. Разрабатывал сервисы на Spring Boot. Использовал базу данных MySQL.',
    },
    {
      id: 3,
      candidateName: 'Мария Волкова',
      source: 'MANUAL',
      status: 'READY',
      createdAt: new Date().toISOString(),
      resumeText:
        'Работала аналитиком данных. Составляла отчёты на Python и писала SQL-запросы для SQLite.',
    },
  ],
  vacancies: [
    {
      id: 1,
      name: 'Java-разработчик',
      archived: false,
      criteria: [
        { id: 1, text: 'Java' },
        { id: 2, text: 'Spring Boot' },
        { id: 3, text: 'PostgreSQL' },
      ],
    },
  ],
  checks: [],
  accepted: [],
  nextId: 10,
};
let state: State;
try {
  state = JSON.parse(localStorage.getItem(storageKey) || 'null') || structuredClone(initial);
} catch {
  state = structuredClone(initial);
}
function persist() {
  localStorage.setItem(storageKey, JSON.stringify(state));
}
function error(message: string, code = 'DEMO_ERROR') {
  const e = new Error(message) as Error & { code: string };
  e.code = code;
  return e;
}
function page<T>(items: T[], p = 0, size = 20): Page<T> {
  return { items: items.slice(p * size, (p + 1) * size), page: p, size, total: items.length };
}
function sortBy<T>(items: T[], sort: string | undefined, direction = 'asc'): T[] {
  if (!sort) return items;
  return [...items].sort((a, b) => {
    const x = (a as Record<string, unknown>)[sort],
      y = (b as Record<string, unknown>)[sort];
    return (
      String(x ?? '').localeCompare(String(y ?? ''), 'ru', { numeric: true }) *
      (direction === 'desc' ? -1 : 1)
    );
  });
}
async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  if (!csrf && init.method && init.method !== 'GET') await getCsrf();
  const headers = new Headers(init.headers);
  if (init.body && !(init.body instanceof FormData))
    headers.set('Content-Type', 'application/json');
  if (csrf && init.method && init.method !== 'GET') headers.set(csrf.headerName, csrf.token);
  headers.set('Accept', 'application/json');
  const res = await fetch(BASE + path, { ...init, headers, credentials: 'include' });
  if (res.status === 403 || res.status === 401) csrf = null;
  if (res.status === 204) return undefined as T;
  const body = await res.json().catch(() => ({}));
  if (res.ok && res.headers.get('content-type')?.includes('text/html'))
    throw error('Проверьте подключение к API');
  if (!res.ok) {
    const e = error(
      body.message || 'Ошибка сервера',
      body.code || `HTTP_${res.status}`,
    ) as Error & { fieldErrors?: Record<string, string> };
    e.fieldErrors = body.fieldErrors;
    if (res.status === 401) window.dispatchEvent(new Event('hireville:unauthorized'));
    throw e;
  }
  return body as T;
}
export async function getCsrf() {
  if (DEMO) {
    csrf = { headerName: 'X-CSRF-TOKEN', token: 'demo-token' };
    return csrf;
  }
  csrf = await request<{ headerName: string; token: string }>('/auth/csrf');
  return csrf;
}
const isDemo = () => DEMO;
export const api = {
  async login(email: string, password: string) {
    if (isDemo()) {
      if (email.trim().toLowerCase() !== 'admin' || password !== '1')
        throw error('Неверный логин или пароль');
      state.profile = { id: 1, name: 'Анна Ким', email: 'admin@hireville.test' };
      persist();
      return state.profile;
    }
    await getCsrf();
    const p = await request<Profile>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({
        email: email.trim().toLowerCase() === 'admin' ? 'admin@hireville.test' : email,
        password,
      }),
    });
    await getCsrf();
    return p;
  },
  async register(name: string, email: string, password: string) {
    if (isDemo()) {
      if (!name.trim() || !email.includes('@') || password.length < 8)
        throw error('Проверьте имя, почту и пароль (не менее 8 символов)');
      state.profile = { id: 1, name, email };
      persist();
      return state.profile;
    }
    await getCsrf();
    const p = await request<Profile>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ name, email, password }),
    });
    await getCsrf();
    return p;
  },
  async logout() {
    if (!isDemo()) await request('/auth/logout', { method: 'POST' });
    csrf = null;
    if (!isDemo()) return;
    state.profile = null;
    persist();
  },
  async me() {
    return isDemo() ? state.profile : request<Profile>('/me');
  },
  async updateProfile(p: Partial<Pick<Profile, 'name' | 'email'>>) {
    if (isDemo()) {
      state.profile = { ...state.profile!, ...p };
      persist();
      return state.profile;
    }
    return request<Profile>('/me', { method: 'PATCH', body: JSON.stringify(p) });
  },
  async changePassword(currentPassword: string, newPassword: string) {
    if (isDemo()) {
      if (!currentPassword || newPassword.length < 8)
        throw error('Новый пароль должен содержать минимум 8 символов');
      return;
    }
    return request('/me/change-password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    });
  },
  async resumes(
    params: {
      page?: number;
      size?: number;
      q?: string;
      sort?: string;
      direction?: string;
      source?: Source;
      status?: ResumeStatus;
      dateFrom?: string;
      dateTo?: string;
    } = {},
  ) {
    if (!isDemo())
      return request<Page<Resume>>(
        '/resumes?' +
          new URLSearchParams(
            Object.entries(params)
              .filter(([, v]) => v !== undefined)
              .map(([k, v]) => [k, String(v)]),
          ),
      );
    let rows = state.resumes.filter(
      (r) =>
        (!params.q || (r.candidateName || '').toLowerCase().includes(params.q.toLowerCase())) &&
        (!params.source || r.source === params.source) &&
        (!params.status || r.status === params.status) &&
        (!params.dateFrom || r.createdAt.slice(0, 10) >= params.dateFrom) &&
        (!params.dateTo || r.createdAt.slice(0, 10) <= params.dateTo),
    );
    return page(sortBy(rows, params.sort, params.direction), params.page, params.size);
  },
  async resume(id: number) {
    return isDemo()
      ? state.resumes.find((r) => r.id === id) || null
      : request<Resume>(`/resumes/${id}`);
  },
  async upload(files: File[]) {
    if (!isDemo()) {
      const form = new FormData();
      files.forEach((f) => form.append('files', f));
      return request<{
        items: { fileName: string; resumeId: number | null; status: string; errorCode?: string }[];
      }>('/resumes/upload', { method: 'POST', body: form });
    }
    const items = files.map((f) => {
      const accepted = /\.(pdf|docx)$/i.test(f.name);
      if (!accepted)
        return {
          fileName: f.name,
          resumeId: null,
          status: 'FAILED',
          errorCode: 'UNSUPPORTED_FORMAT',
        };
      const id = state.nextId++;
      state.resumes.unshift({
        id,
        candidateName: f.name.replace(/\.(pdf|docx)$/i, ''),
        source: 'MANUAL',
        status: 'NO_TEXT',
        createdAt: new Date().toISOString(),
        resumeText: '',
      });
      return { fileName: f.name, resumeId: id, status: 'NO_TEXT' };
    });
    persist();
    return { items };
  },
  async updateResume(id: number, candidateName: string) {
    if (isDemo()) {
      const r = state.resumes.find((x) => x.id === id);
      if (!r) throw error('Резюме не найдено');
      r.candidateName = candidateName;
      persist();
      return r;
    }
    return request<Resume>(`/resumes/${id}`, {
      method: 'PATCH',
      body: JSON.stringify({ candidateName }),
    });
  },
  async deleteResume(id: number) {
    if (isDemo()) {
      state.resumes = state.resumes.filter((r) => r.id !== id);
      persist();
      return;
    }
    return request(`/resumes/${id}`, { method: 'DELETE' });
  },
  async vacancies(
    params: {
      page?: number;
      size?: number;
      q?: string;
      sort?: string;
      direction?: string;
      archived?: boolean;
      minCriteria?: number;
      maxCriteria?: number;
    } = {},
  ) {
    if (!isDemo()) {
      const result = await request<
        Page<Omit<Vacancy, 'criteria'> & { criteria?: Vacancy['criteria'] }>
      >(
        '/vacancies?' +
          new URLSearchParams(
            Object.entries(params)
              .filter(([, v]) => v !== undefined)
              .map(([k, v]) => [k, String(v)]),
          ),
      );
      // The list endpoint returns summaries. Fetch details only where the cards need them.
      return { ...result, items: result.items.map((v) => ({ ...v, criteria: v.criteria ?? [] })) };
    }
    const rows = state.vacancies.filter(
      (v) =>
        (params.archived === undefined || v.archived === params.archived) &&
        (!params.q || v.name.toLowerCase().includes(params.q.toLowerCase())) &&
        (params.minCriteria === undefined || v.criteria.length >= params.minCriteria) &&
        (params.maxCriteria === undefined || v.criteria.length <= params.maxCriteria),
    );
    return page(sortBy(rows, params.sort, params.direction), params.page, params.size);
  },
  async vacancy(id: number) {
    return isDemo()
      ? state.vacancies.find((v) => v.id === id) || null
      : request<Vacancy>(`/vacancies/${id}`);
  },
  async saveVacancy(id: number | null, name: string, criteria: string[]) {
    if (isDemo()) {
      if (!name.trim() || !criteria.length || criteria.some((x) => !x.trim()))
        throw error('Заполните название и хотя бы одно условие');
      if (id) {
        const v = state.vacancies.find((v) => v.id === id)!;
        v.name = name;
        v.criteria = criteria.map((text, i) => ({ id: v.criteria[i]?.id || state.nextId++, text }));
        persist();
        return v;
      }
      const v = {
        id: state.nextId++,
        name,
        archived: false,
        criteria: criteria.map((text) => ({ id: state.nextId++, text })),
      };
      state.vacancies.unshift(v);
      persist();
      return v;
    }
    const body = { name, criteria: criteria.map((text) => ({ text })) };
    return id
      ? request<Vacancy>(`/vacancies/${id}`, { method: 'PATCH', body: JSON.stringify(body) })
      : request<Vacancy>('/vacancies', { method: 'POST', body: JSON.stringify(body) });
  },
  async archiveVacancy(id: number, archived: boolean) {
    if (isDemo()) {
      const v = state.vacancies.find((v) => v.id === id)!;
      v.archived = archived;
      persist();
      return v;
    }
    return request<Vacancy>(`/vacancies/${id}`, {
      method: 'PATCH',
      body: JSON.stringify({ archived }),
    });
  },
  async createCheck(vacancyId: number, resumeIds: number[], notifyByEmail: boolean) {
    if (!isDemo())
      return request<{ id: number; status: CheckStatus }>('/checks', {
        method: 'POST',
        body: JSON.stringify({ vacancyId, resumeIds, notifyByEmail }),
      });
    const vacancy = state.vacancies.find((v) => v.id === vacancyId)!;
    const id = state.nextId++;
    const c: Check = {
      id,
      vacancyId,
      vacancyName: vacancy.name,
      status: 'RUNNING',
      createdAt: new Date().toISOString(),
      resumeCount: resumeIds.length,
      criteriaCount: vacancy.criteria.length,
      progress: { total: resumeIds.length, completed: 0, failed: 0 },
      criteria: vacancy.criteria,
      results: [],
    };
    state.checks.unshift(c);
    persist();
    resumeIds.forEach((rid, index) =>
      setTimeout(
        () => {
          const run = state.checks.find((x) => x.id === id);
          const resume = state.resumes.find((x) => x.id === rid);
          if (!run || !resume) return;
          const texts = vacancy.criteria.map((cr) => {
            const t = (resume.resumeText || '').toLowerCase(),
              s = cr.text.toLowerCase();
            const hit = t.includes(s.trim());
            return {
              criterionId: cr.id || 0,
              status:
                resume.status === 'NO_TEXT'
                  ? 'INSUFFICIENT_DATA'
                  : hit
                    ? 'MATCHED'
                    : 'INSUFFICIENT_DATA',
              explanation:
                resume.status === 'NO_TEXT'
                  ? 'В резюме не удалось извлечь текст.'
                  : hit
                    ? 'В тексте резюме найдено подтверждение критерия.'
                    : 'В резюме не найдено явного подтверждения критерия.',
              quote: hit
                ? resume.resumeText
                    ?.split('.')
                    .find((x) => x.toLowerCase().includes(s.trim()))
                    ?.trim() || null
                : null,
            } as const;
          });
          const matched = texts.filter((x) => x.status === 'MATCHED').length;
          run.results.push({
            resumeId: rid,
            candidateName: resume.candidateName || 'Имя не указано',
            status: 'COMPLETED',
            rank: null,
            matchedCount: matched,
            insufficientDataCount: texts.filter((x) => x.status === 'INSUFFICIENT_DATA').length,
            notMatchedCount: 0,
            accepted: state.accepted.some((a) => a.resumeId === rid && a.vacancyId === vacancyId),
            criterionResults: texts,
          });
          run.progress.completed++;
          if (run.progress.completed === run.progress.total) {
            run.status = 'COMPLETED';
            const sorted = [...run.results].sort((a, b) => b.matchedCount - a.matchedCount);
            run.results = sorted;
            let rank = 0,
              last = -1;
            sorted.forEach((r, i) => {
              if (r.matchedCount !== last) rank = i + 1;
              r.rank = rank;
              last = r.matchedCount;
            });
          }
          persist();
          window.dispatchEvent(new Event('hireville:updated'));
        },
        900 + index * 1100,
      ),
    );
    return { id, status: 'RUNNING' as const };
  },
  async checks(
    params: {
      page?: number;
      size?: number;
      q?: string;
      sort?: string;
      direction?: string;
      vacancyId?: number;
      status?: string;
      dateFrom?: string;
      dateTo?: string;
      minResumes?: number;
      maxResumes?: number;
      minCriteria?: number;
      maxCriteria?: number;
    } = {},
  ) {
    if (!isDemo())
      return request<Page<Check>>(
        '/checks?' +
          new URLSearchParams(
            Object.entries(params)
              .filter(([, v]) => v !== undefined)
              .map(([k, v]) => [k, String(v)]),
          ),
      );
    const rows = state.checks.filter(
      (c) =>
        (!params.q || c.vacancyName.toLowerCase().includes(params.q.toLowerCase())) &&
        (!params.vacancyId || c.vacancyId === params.vacancyId) &&
        (!params.status || c.status === params.status) &&
        (!params.dateFrom || c.createdAt.slice(0, 10) >= params.dateFrom) &&
        (!params.dateTo || c.createdAt.slice(0, 10) <= params.dateTo) &&
        (!params.minResumes || c.resumeCount >= params.minResumes) &&
        (!params.maxResumes || c.resumeCount <= params.maxResumes) &&
        (!params.minCriteria || c.criteriaCount >= params.minCriteria) &&
        (!params.maxCriteria || c.criteriaCount <= params.maxCriteria),
    );
    return page(sortBy(rows, params.sort, params.direction), params.page, params.size);
  },
  async check(id: number) {
    if (!isDemo()) return request<Check>(`/checks/${id}`);
    const c = state.checks.find((c) => c.id === id);
    if (!c) throw error('Проверка не найдена');
    return structuredClone(c);
  },
  async retryCheck(id: number) {
    if (!isDemo())
      return request<{ id: number; requeuedCount: number }>(`/checks/${id}/retry`, {
        method: 'POST',
      });
    const c = state.checks.find((c) => c.id === id)!;
    const failed = c.results.filter((r) => r.status === 'FAILED').map((r) => r.resumeId);
    if (!failed.length) throw error('Нет резюме для повтора');
    c.status = 'RUNNING';
    c.progress.failed = 0;
    return { id, requeuedCount: failed.length };
  },
  async deleteCheck(id: number) {
    if (!isDemo()) return request(`/checks/${id}`, { method: 'DELETE' });
    state.checks = state.checks.filter((c) => c.id !== id);
    persist();
  },
  async accepted(
    params: {
      page?: number;
      size?: number;
      q?: string;
      sort?: string;
      direction?: string;
      vacancyId?: number;
      dateFrom?: string;
      dateTo?: string;
    } = {},
  ) {
    if (!isDemo())
      return request<Page<AcceptedCandidate>>(
        '/accepted-candidates?' +
          new URLSearchParams(
            Object.entries(params)
              .filter(([, v]) => v !== undefined)
              .map(([k, v]) => [k, String(v)]),
          ),
      );
    const rows = state.accepted.filter(
      (a) =>
        (!params.q ||
          a.candidateName.toLowerCase().includes(params.q.toLowerCase()) ||
          a.vacancyName.toLowerCase().includes(params.q.toLowerCase())) &&
        (!params.vacancyId || a.vacancyId === params.vacancyId) &&
        (!params.dateFrom || a.acceptedAt.slice(0, 10) >= params.dateFrom) &&
        (!params.dateTo || a.acceptedAt.slice(0, 10) <= params.dateTo),
    );
    return page(sortBy(rows, params.sort, params.direction), params.page, params.size);
  },
  async setAccepted(vacancyId: number, resumeId: number, accepted: boolean) {
    if (!isDemo())
      return request(`/vacancies/${vacancyId}/accepted-candidates/${resumeId}`, {
        method: accepted ? 'PUT' : 'DELETE',
      });
    if (accepted) {
      const r = state.resumes.find((r) => r.id === resumeId)!,
        v = state.vacancies.find((v) => v.id === vacancyId)!;
      if (!state.accepted.some((a) => a.vacancyId === vacancyId && a.resumeId === resumeId))
        state.accepted.push({
          resumeId,
          candidateName: r.candidateName || 'Имя не указано',
          vacancyId,
          vacancyName: v.name,
          acceptedAt: new Date().toISOString(),
        });
    } else
      state.accepted = state.accepted.filter(
        (a) => !(a.vacancyId === vacancyId && a.resumeId === resumeId),
      );
    for (const check of state.checks) {
      if (check.vacancyId !== vacancyId) continue;
      for (const r of check.results) if (r.resumeId === resumeId) r.accepted = accepted;
    }
    persist();
  },
  async importVacancy(vacancyUrl: string, dailyImport: boolean, notifyByEmail: boolean) {
    const match = /^https:\/\/(?:www\.)?hh\.(?:ru|kz)\/vacancy\/(\d{1,20})\/?(?:[?#].*)?$/i.exec(
      vacancyUrl.trim(),
    );
    if (!match) throw error('Укажите ссылку вида https://hh.kz/vacancy/12345');
    const key = match[1];
    if (isDemo()) {
      const ids = (state.imported ??= []);
      if (ids.includes(key)) return 0;
      ids.push(key);
      for (const [candidateName, resumeText] of [
        ['Анна Орлова', 'Java, Spring Boot, PostgreSQL. Разрабатывала REST API.'],
        ['Данияр Касымов', 'Java, SQL, JUnit. Поддерживал серверные приложения.'],
      ]) {
        state.resumes.unshift({
          id: state.nextId++,
          candidateName,
          resumeText,
          source: 'HH',
          status: 'READY',
          createdAt: new Date().toISOString(),
        });
      }
      persist();
      return 2;
    }
    type SourceRow = { id: number; externalVacancyId: string };
    const sources = await request<Page<SourceRow>>('/hh/sources?size=100&q=' + key);
    let source = sources.items.find((x) => x.externalVacancyId === key);
    if (!source) {
      source = await request<SourceRow>('/hh/sources', {
        method: 'POST',
        body: JSON.stringify({ vacancyUrl, dailyImport, notifyByEmail }),
      });
    } else {
      await request('/hh/sources/' + source.id, {
        method: 'PATCH',
        body: JSON.stringify({ dailyImport, notifyByEmail }),
      });
    }
    const result = await request<{ importedCount: number }>(
      '/hh/sources/' + source.id + '/import',
      { method: 'POST' },
    );
    return result.importedCount;
  },
};
export const demoMode = DEMO;
