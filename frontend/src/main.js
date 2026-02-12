const configuredBase =
  window.__STAFF_SCHEDULE_API_BASE__ ||
  (typeof process !== "undefined" ? process.env?.STAFF_SCHEDULE_API_BASE : "") ||
  "http://localhost:3000";

const endpointOverrides = window.__STAFF_SCHEDULE_ENDPOINTS__ || {};
const apiBase = configuredBase.replace(/\/+$/, "");
const AUTH_STORAGE_KEY = "staffScheduleAuth";

const endpointTemplates = {
  login: endpointOverrides.login || window.__STAFF_SCHEDULE_LOGIN_PATH__ || "/auth/login",
  session: endpointOverrides.session || window.__STAFF_SCHEDULE_SESSION_PATH__ || "/auth/me",
  schedules: endpointOverrides.schedules || "/api/companies/{companyId}/schedules",
  scheduleEntry: endpointOverrides.scheduleEntry || "/api/companies/{companyId}/schedules/{username}",
  users: endpointOverrides.users || "/api/companies/{companyId}/users",
  userEntry: endpointOverrides.userEntry || "/api/companies/{companyId}/users/{username}",
};

const loginViewEl = document.getElementById("login-view");
const appViewEl = document.getElementById("app-view");
const appUserInfoEl = document.getElementById("app-user-info");
const apiUrlEl = document.getElementById("api-url");
const activityOutputEl = document.getElementById("activity-output");
const loginFormEl = document.getElementById("login-form");
const authStatusEl = document.getElementById("auth-status");
const logoutButtonEl = document.getElementById("logout-btn");
const companyInputEl = document.getElementById("company-input");
const usernameInputEl = document.getElementById("username-input");
const passwordInputEl = document.getElementById("password-input");
const weekStartInputEl = document.getElementById("week-start-input");
const loadScheduleButtonEl = document.getElementById("load-schedule-btn");
const refreshScheduleButtonEl = document.getElementById("schedule-refresh-btn");
const saveScheduleButtonEl = document.getElementById("save-schedule-btn");
const scheduleLockHintEl = document.getElementById("schedule-lock-hint");
const scheduleTableEl = document.getElementById("schedule-table");
const scheduleTableBodyEl = document.getElementById("schedule-table-body");
const scheduleCardsEl = document.getElementById("schedule-cards");
const mobileScheduleToggleEl = document.getElementById("mobile-schedule-toggle");
const adminCardEl = document.getElementById("admin-card");
const adminStatusEl = document.getElementById("admin-status");
const usersRefreshButtonEl = document.getElementById("users-refresh-btn");
const usersTableBodyEl = document.getElementById("users-table-body");
const createUserFormEl = document.getElementById("create-user-form");
const newUserUsernameEl = document.getElementById("new-user-username");
const newUserPasswordEl = document.getElementById("new-user-password");
const newUserRoleEl = document.getElementById("new-user-role");

const state = {
  schedules: [],
  users: [],
  selectedWeekStart: "",
  pendingEdits: {},
  mobileView: 'table', // 'table' or 'cards'
};

apiUrlEl.textContent = `Base URL: ${apiBase}`;
weekStartInputEl.value = toDateInputValue(getCurrentWeekStartDate());
state.selectedWeekStart = weekStartInputEl.value;

function switchView(authenticated) {
  const showLogin = !authenticated;
  loginViewEl.classList.toggle("hidden", !showLogin);
  loginViewEl.setAttribute("aria-hidden", showLogin ? "false" : "true");
  appViewEl.classList.toggle("hidden", showLogin);
  appViewEl.setAttribute("aria-hidden", showLogin ? "true" : "false");
  if (authenticated) {
    const auth = getCurrentAuth();
    const roleText = auth?.role ? ` (${auth.role})` : "";
    appUserInfoEl.textContent = `Signed in as ${auth?.company || "company?"}/${auth?.username || "user?"}${roleText}`;
  }
}

function readAuthState() {
  const serialized = localStorage.getItem(AUTH_STORAGE_KEY);
  if (!serialized) {
    return null;
  }
  try {
    const parsed = JSON.parse(serialized);
    return parsed && typeof parsed === "object" ? parsed : null;
  } catch {
    return null;
  }
}

function writeAuthState(authState) {
  if (!authState) {
    localStorage.removeItem(AUTH_STORAGE_KEY);
    return;
  }
  localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(authState));
}

function decodeRoleFromToken(token) {
  if (!token || typeof token !== "string") {
    return null;
  }
  const tokenPart = token.split(".")[1];
  if (!tokenPart) {
    return null;
  }
  try {
    const payload = atob(tokenPart.replace(/-/g, "+").replace(/_/g, "/"));
    const values = payload.split("|");
    return values[2] || null;
  } catch {
    return null;
  }
}

function toAuthState(payload, company, username) {
  if (!payload || typeof payload !== "object") {
    return null;
  }

  const token = payload.token || payload.accessToken || payload.sessionToken;
  const sessionId = payload.sessionId || payload.session || payload.id;
  if (!token && !sessionId) {
    return null;
  }

  return {
    token: token || null,
    sessionId: sessionId || null,
    company: payload.company || company,
    username: payload.username || payload.user || username,
    role: payload.role || decodeRoleFromToken(token),
  };
}

function setAuthStatus(message, isError = false) {
  authStatusEl.textContent = message;
  authStatusEl.classList.toggle("error", isError);
  authStatusEl.classList.toggle("success", !isError && message.includes("successful"));
}

function setActivity(message) {
  activityOutputEl.textContent = message;
}

function getCurrentAuth() {
  return readAuthState();
}

function clearAuth(message) {
  writeAuthState(null);
  state.schedules = [];
  state.users = [];
  state.pendingEdits = {};
  renderAll();
  if (message) {
    setActivity(message);
  }
}

function buildAuthHeaders() {
  const auth = getCurrentAuth();
  const headers = {};
  if (!auth) {
    return headers;
  }
  if (auth.token) {
    headers.Authorization = `Bearer ${auth.token}`;
  }
  if (auth.sessionId) {
    headers["X-Session-Id"] = auth.sessionId;
  }
  if (auth.company) {
    headers["X-Company"] = auth.company;
  }
  return headers;
}

async function safeParseJson(response) {
  try {
    return await response.json();
  } catch {
    return null;
  }
}

function normalizeErrorMessage(payload, fallback) {
  if (!payload || typeof payload !== "object") {
    return fallback;
  }
  return payload.message || payload.error || payload.code || fallback;
}

function interpolatePath(template, auth, values = {}) {
  return template
    .replace("{companyId}", encodeURIComponent(values.companyId || auth?.company || ""))
    .replace("{username}", encodeURIComponent(values.username || auth?.username || ""));
}

function withWeekQuery(path, weekStart) {
  if (!weekStart) {
    return path;
  }
  const divider = path.includes("?") ? "&" : "?";
  return `${path}${divider}weekStartDate=${encodeURIComponent(weekStart)}`;
}

async function requestJson(path, options = {}) {
  const response = await fetch(`${apiBase}${path}`, {
    method: options.method || "GET",
    headers: {
      ...buildAuthHeaders(),
      ...(options.body ? { "Content-Type": "application/json" } : {}),
      ...(options.headers || {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  if (response.status === 401 || response.status === 403) {
    clearAuth("Session expired or unauthorized. Please sign in again.");
    return { ok: false, unauthorized: true };
  }

  const payload = await safeParseJson(response);
  if (!response.ok) {
    return {
      ok: false,
      status: response.status,
      statusText: response.statusText,
      error: normalizeErrorMessage(payload, response.statusText),
      payload,
    };
  }

  return {
    ok: true,
    status: response.status,
    payload,
  };
}

async function requestWithFallback(paths, options = {}) {
  let lastFailure = null;
  for (const path of paths) {
    const result = await requestJson(path, options);
    if (result.ok || result.unauthorized) {
      return result;
    }
    lastFailure = result;
    if (result.status !== 404) {
      return result;
    }
  }
  return lastFailure || { ok: false, error: "No endpoint candidates configured." };
}

function normalizeScheduleRows(payload) {
  const rowsRaw = Array.isArray(payload)
    ? payload
    : payload?.entries || payload?.rows || payload?.items || payload?.schedules || payload?.data || [];

  if (!Array.isArray(rowsRaw)) {
    return [];
  }

  return rowsRaw.map((row) => {
    return {
      username: String(row.userId || row.username || row.user || row.userName || row.name || ""),
      hours: Number.isFinite(Number(row.hours)) ? Number(row.hours) : 0,
      locked: Boolean(row.locked || row.isLocked || row.readOnly),
      weekStartDate: row.weekStartDate || payload?.weekStartDate || state.selectedWeekStart,
    };
  });
}

function normalizeUsers(payload) {
  const rowsRaw = Array.isArray(payload)
    ? payload
    : payload?.rows || payload?.items || payload?.users || payload?.data || [];

  if (!Array.isArray(rowsRaw)) {
    return [];
  }

  return rowsRaw.map((entry) => ({
    username: String(entry.username || entry.user || entry.userName || ""),
    role: String(entry.role || "user").toLowerCase() === "admin" ? "admin" : "user",
  }));
}

function formatHours(value) {
  const numeric = Number(value);
  if (!Number.isFinite(numeric)) {
    return "0";
  }
  return String(Math.max(0, numeric));
}

function getCurrentWeekStartDate() {
  return getWeekStartDate(new Date());
}

function getWeekStartDate(dateValue) {
  const date = new Date(dateValue);
  const day = date.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  date.setHours(0, 0, 0, 0);
  date.setDate(date.getDate() + diff);
  return date;
}

function toDateInputValue(dateValue) {
  const date = new Date(dateValue);
  date.setHours(0, 0, 0, 0);
  return date.toISOString().slice(0, 10);
}

function isWeekLockedBySundayCutoff(weekStartValue) {
  if (!weekStartValue) {
    return false;
  }
  const weekStartDate = getWeekStartDate(new Date(`${weekStartValue}T00:00:00`));
  const cutoff = new Date(weekStartDate);
  cutoff.setDate(cutoff.getDate() + 6);
  cutoff.setHours(23, 59, 59, 0);
  return Date.now() >= cutoff.getTime();
}

function isAdmin(auth) {
  return auth?.role === "admin";
}

function normalizeUsername(value) {
  return String(value || "").trim().toLowerCase();
}

function buildScheduleLoadPaths(auth, weekStartValue) {
  const base = interpolatePath(endpointTemplates.schedules, auth);
  return [withWeekQuery(base, weekStartValue)];
}

function buildScheduleSavePaths(auth, username) {
  return [interpolatePath(endpointTemplates.scheduleEntry, auth, { username })];
}

function buildUsersLoadPaths(auth) {
  return [
    interpolatePath(endpointTemplates.users, auth),
    interpolatePath(`${endpointTemplates.users}/list`, auth),
  ];
}

function buildUserCreatePaths(auth) {
  return [
    interpolatePath(endpointTemplates.users, auth),
  ];
}

function buildUserUpdatePaths(auth, username) {
  return [
    interpolatePath(endpointTemplates.userEntry, auth, { username }),
    interpolatePath(endpointTemplates.users, auth),
  ];
}

function getEffectiveCellState(row, dayKey) {
  const auth = getCurrentAuth();
  const rowIsSelf = normalizeUsername(row.username) === normalizeUsername(auth?.username);
  const lockedByWeek = isWeekLockedBySundayCutoff(state.selectedWeekStart);
  const editable = Boolean(auth && rowIsSelf && !lockedByWeek && !row.locked);
  return {
    hours: Number.isFinite(Number(row.hours)) ? Number(row.hours) : 0,
    editable,
    lockedByWeek,
  };
}

function updateLockHint() {
  const auth = getCurrentAuth();
  if (!auth) {
    scheduleLockHintEl.textContent = "Sign in to load schedule data.";
    return;
  }
  if (isWeekLockedBySundayCutoff(state.selectedWeekStart)) {
    scheduleLockHintEl.textContent =
      "This week is locked after Sunday 23:59:59 and is no longer editable.";
    return;
  }
  scheduleLockHintEl.textContent = "Only your own row is editable before the Sunday cutoff.";
}

function renderAuthStatus() {
  const auth = getCurrentAuth();
  if (!auth) {
    setAuthStatus("Not signed in.");
    return;
  }
  const roleText = auth.role ? ` (${auth.role})` : "";
  setAuthStatus(`Signed in as ${auth.company || "company?"}/${auth.username || "user?"}${roleText}.`);
}

function renderScheduleTable() {
  const auth = getCurrentAuth();
  
  if (!state.schedules.length) {
    scheduleTableBodyEl.innerHTML = `<tr><td colspan="8">No schedule loaded.</td></tr>`;
    scheduleCardsEl.innerHTML = `<div class="card-placeholder">No schedule loaded.</div>`;
    return;
  }

  // Render table view
  const rowsHtml = state.schedules
    .map((row) => {
      const rowLockedByWeek = isWeekLockedBySundayCutoff(state.selectedWeekStart);
      const rowClass = rowLockedByWeek || row.locked ? "locked-row" : "";
      const { hours, editable } = getEffectiveCellState(row);
      const cellClasses = editable ? "editable-cell" : "locked-cell";
      const value = formatHours(hours);
      const meBadge =
        normalizeUsername(row.username) === normalizeUsername(auth?.username)
          ? ' <span class="badge">You</span>'
          : "";
      return `<tr class="${rowClass}">
        <th>${row.username}${meBadge}</th>
        <td class="${cellClasses}">
          <input
            type="number"
            min="0"
            step="1"
            data-hours-username="${row.username}"
            value="${value}"
            ${editable ? "" : "disabled"}
          />
        </td>
      </tr>`;
    })
    .join("");

  scheduleTableBodyEl.innerHTML = rowsHtml;

  // Render card view
  const cardsHtml = state.schedules
    .map((row) => {
      const rowLockedByWeek = isWeekLockedBySundayCutoff(state.selectedWeekStart);
      const isLocked = rowLockedByWeek || row.locked;
      const { hours, editable } = getEffectiveCellState(row);
      const cardClass = isLocked ? "schedule-card locked" : "schedule-card";
      const value = formatHours(hours);
      const meBadge =
        normalizeUsername(row.username) === normalizeUsername(auth?.username)
          ? ' <span class="badge">You</span>'
          : "";
      
      return `<div class="${cardClass}">
        <div class="schedule-card-header">
          <span class="schedule-card-title">${row.username}${meBadge}</span>
          <span class="status">${isLocked ? "Locked" : "Editable"}</span>
        </div>
        <div class="schedule-card-hours">
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Mon</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Tue</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Wed</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Thu</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Fri</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Sat</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
          <div class="schedule-hour-item">
            <span class="schedule-hour-label">Sun</span>
            <input
              type="number"
              min="0"
              step="1"
              class="schedule-hour-input"
              data-hours-username="${row.username}"
              value="${value}"
              ${editable ? "" : "disabled"}
            />
          </div>
        </div>
      </div>`;
    })
    .join("");

  scheduleCardsEl.innerHTML = cardsHtml;
}

function renderAdminSection() {
  const auth = getCurrentAuth();
  const visible = Boolean(auth && isAdmin(auth));
  adminCardEl.classList.toggle("hidden", !visible);
  adminCardEl.setAttribute("aria-hidden", visible ? "false" : "true");

  if (!visible) {
    adminStatusEl.textContent = auth
      ? "Admin role required to manage users."
      : "Sign in as an admin to manage users.";
    usersTableBodyEl.innerHTML = `<tr><td colspan="3">No users loaded.</td></tr>`;
    return;
  }

  if (!state.users.length) {
    usersTableBodyEl.innerHTML = `<tr><td colspan="3">No users loaded.</td></tr>`;
    return;
  }

  const rowsHtml = state.users
    .map(
      (user) => `<tr>
      <th>${user.username}</th>
      <td>
        <select data-user-role="${user.username}">
          <option value="user" ${user.role === "user" ? "selected" : ""}>user</option>
          <option value="admin" ${user.role === "admin" ? "selected" : ""}>admin</option>
        </select>
      </td>
      <td>
        <button type="button" data-save-user="${user.username}" class="btn-secondary">Save role</button>
      </td>
    </tr>`
    )
    .join("");

  usersTableBodyEl.innerHTML = rowsHtml;
}

function renderAll() {
  const auth = getCurrentAuth();
  switchView(!!auth);
  renderAuthStatus();
  updateLockHint();
  renderScheduleTable();
  renderAdminSection();
  updateMobileViewVisibility();
}

function updateMobileViewVisibility() {
  const isMobileView = window.innerWidth <= 480;
  
  if (isMobileView) {
    mobileScheduleToggleEl.classList.remove('hidden');
    scheduleTableEl.parentElement.classList.add('hidden');
    scheduleCardsEl.classList.add('hidden');
    
    if (state.mobileView === 'table') {
      scheduleTableEl.parentElement.classList.remove('hidden');
    } else {
      scheduleCardsEl.classList.remove('hidden');
    }
  } else {
    mobileScheduleToggleEl.classList.add('hidden');
    scheduleTableEl.parentElement.classList.remove('hidden');
    scheduleCardsEl.classList.add('hidden');
  }
}

async function loadSchedules() {
  const auth = getCurrentAuth();
  if (!auth) {
    setActivity("Please sign in first.");
    return;
  }

  const paths = buildScheduleLoadPaths(auth, state.selectedWeekStart);
  const result = await requestWithFallback(paths);
  if (!result?.ok) {
    setActivity(`Failed to load schedules: ${result?.error || "request error"}`);
    return;
  }

  state.schedules = normalizeScheduleRows(result.payload);
  state.pendingEdits = {};
  renderAll();
  setActivity(`Loaded ${state.schedules.length} schedule rows for week ${state.selectedWeekStart}.`);
}

function collectSelfRowPatch() {
  const auth = getCurrentAuth();
  if (!auth) {
    return null;
  }

  const selfRow = state.schedules.find(
    (row) => normalizeUsername(row.username) === normalizeUsername(auth.username)
  );
  if (!selfRow) {
    return null;
  }

  const input = scheduleTableBodyEl.querySelector(
    `input[data-hours-username="${CSS.escape(selfRow.username)}"]`
  );
  const hours = Number.isFinite(Number(input?.value)) ? Number(input.value) : Number(selfRow.hours);

  return {
    username: selfRow.username,
    weekStartDate: state.selectedWeekStart,
    hours: Math.max(0, Math.round(hours)),
  };
}

async function saveMySchedule() {
  const auth = getCurrentAuth();
  if (!auth) {
    setActivity("Please sign in first.");
    return;
  }
  if (isWeekLockedBySundayCutoff(state.selectedWeekStart)) {
    setActivity("Prior weeks are locked and cannot be edited.");
    return;
  }

  const patch = collectSelfRowPatch();
  if (!patch) {
    setActivity("No editable row found for current user.");
    return;
  }

  // Show loading state on mobile
  const saveButton = document.getElementById("save-schedule-btn");
  const originalButtonText = saveButton.textContent;
  saveButton.textContent = "Saving...";
  saveButton.disabled = true;

  try {
    const paths = buildScheduleSavePaths(auth, patch.username);
    const result = await requestWithFallback(paths, {
      method: "PUT",
      body: {
        weekStartDate: patch.weekStartDate,
        hours: patch.hours,
      },
    });
    if (!result?.ok) {
      setActivity(`Failed to save schedule: ${result?.error || "request error"}`);
      return;
    }

    setActivity("Schedule saved for your row.");
    await loadSchedules();
  } finally {
    // Restore button state
    saveButton.textContent = originalButtonText;
    saveButton.disabled = false;
  }
}

async function loadUsers() {
  const auth = getCurrentAuth();
  if (!auth || !isAdmin(auth)) {
    return;
  }

  const result = await requestWithFallback(buildUsersLoadPaths(auth));
  if (!result?.ok) {
    adminStatusEl.textContent = `Failed to load users: ${result?.error || "request error"}`;
    return;
  }

  state.users = normalizeUsers(result.payload);
  adminStatusEl.textContent = `Loaded ${state.users.length} users.`;
  renderAdminSection();
}

async function createUser(event) {
  event.preventDefault();
  const auth = getCurrentAuth();
  if (!auth || !isAdmin(auth)) {
    return;
  }

  const username = newUserUsernameEl.value.trim();
  const password = newUserPasswordEl.value;
  const role = newUserRoleEl.value === "admin" ? "admin" : "user";
  if (!username || !password) {
    adminStatusEl.textContent = "Username and password are required.";
    return;
  }

  const result = await requestWithFallback(buildUserCreatePaths(auth), {
    method: "POST",
    body: { username, password, role },
  });
  if (!result?.ok) {
    adminStatusEl.textContent = `Failed to add user: ${result?.error || "request error"}`;
    return;
  }

  newUserUsernameEl.value = "";
  newUserPasswordEl.value = "";
  newUserRoleEl.value = "user";
  adminStatusEl.textContent = `User ${username} added.`;
  await loadUsers();
}

async function saveUserRole(username) {
  const auth = getCurrentAuth();
  if (!auth || !isAdmin(auth)) {
    return;
  }

  const roleSelect = usersTableBodyEl.querySelector(
    `select[data-user-role="${CSS.escape(username)}"]`
  );
  const role = roleSelect?.value === "admin" ? "admin" : "user";
  const paths = buildUserUpdatePaths(auth, username);

  let result = await requestWithFallback(paths, {
    method: "PUT",
    body: { username, role },
  });
  if (!result?.ok) {
    result = await requestWithFallback(paths, {
      method: "PATCH",
      body: { role },
    });
  }

  if (!result?.ok) {
    adminStatusEl.textContent = `Failed to update ${username}: ${result?.error || "request error"}`;
    return;
  }

  adminStatusEl.textContent = `Updated role for ${username}.`;
  await loadUsers();
}

async function syncSessionContextIfAvailable() {
  const auth = getCurrentAuth();
  if (!auth) {
    return;
  }

  const sessionPath = endpointTemplates.session;
  const result = await requestJson(sessionPath);
  if (!result?.ok || !result.payload || typeof result.payload !== "object") {
    return;
  }

  const merged = {
    ...auth,
    company: result.payload.company || auth.company,
    username: result.payload.username || result.payload.user || auth.username,
    role: result.payload.role || auth.role,
  };
  writeAuthState(merged);
}

logoutButtonEl.addEventListener("click", () => {
  clearAuth("Signed out.");
});

loginFormEl.addEventListener("submit", async (event) => {
  event.preventDefault();
  
  // Mobile-friendly form validation
  const company = companyInputEl.value.trim();
  const username = usernameInputEl.value.trim();
  const password = passwordInputEl.value;
  
  if (!company || !username || !password) {
    setAuthStatus("Please fill in all fields.", true);
    return;
  }

  // Show loading state
  const loginButton = document.getElementById("login-btn");
  const originalButtonText = loginButton.textContent;
  loginButton.textContent = "Signing in...";
  loginButton.disabled = true;
  
  setActivity("Signing in...");
  setAuthStatus("Signing in...");

  try {
    const result = await requestJson(endpointTemplates.login, {
      method: "POST",
      body: { company, username, password },
    });

    if (!result?.ok) {
      writeAuthState(null);
      renderAll();
      setAuthStatus("Sign in failed. Check credentials.", true);
      setActivity(`Sign in failed: ${result?.error || "request error"}`);
      return;
    }

    const authState = toAuthState(result.payload, company, username);
    if (!authState) {
      writeAuthState(null);
      renderAll();
      setAuthStatus("Sign in failed: missing token/session in response.", true);
      setActivity("Login response did not include a usable token or session id.");
      return;
    }

    writeAuthState(authState);
    passwordInputEl.value = "";
    await syncSessionContextIfAvailable();
    renderAll();
    setActivity("Sign in successful.");
    setAuthStatus("Sign in successful.");
    await loadSchedules();
    await loadUsers();
  } finally {
    // Restore button state
    loginButton.textContent = originalButtonText;
    loginButton.disabled = false;
  }
});

weekStartInputEl.addEventListener("change", () => {
  state.selectedWeekStart = weekStartInputEl.value;
  renderAll();
});

loadScheduleButtonEl.addEventListener("click", async () => {
  state.selectedWeekStart = weekStartInputEl.value;
  await loadSchedules();
});

refreshScheduleButtonEl.addEventListener("click", async () => {
  await loadSchedules();
});

saveScheduleButtonEl.addEventListener("click", async () => {
  await saveMySchedule();
});

usersRefreshButtonEl.addEventListener("click", async () => {
  await loadUsers();
});

createUserFormEl.addEventListener("submit", createUser);

usersTableBodyEl.addEventListener("click", async (event) => {
  const button = event.target.closest("button[data-save-user]");
  if (!button) {
    return;
  }
  const username = button.getAttribute("data-save-user");
  if (!username) {
    return;
  }
  await saveUserRole(username);
});

scheduleTableBodyEl.addEventListener("input", (event) => {
  const input = event.target.closest("input[data-hours-username]");
  if (!input) {
    return;
  }

  const username = input.getAttribute("data-hours-username");
  if (!username) {
    return;
  }

  state.pendingEdits[username] = input.value;
});

// Handle input events from mobile card view
scheduleCardsEl.addEventListener("input", (event) => {
  const input = event.target.closest("input[data-hours-username]");
  if (!input) {
    return;
  }

  const username = input.getAttribute("data-hours-username");
  if (!username) {
    return;
  }

  state.pendingEdits[username] = input.value;
});

// Mobile view toggle handler
mobileScheduleToggleEl.addEventListener("click", (event) => {
  const button = event.target.closest(".toggle-btn");
  if (!button) {
    return;
  }

  const view = button.getAttribute("data-view");
  if (!view) {
    return;
  }

  state.mobileView = view;
  
  // Update button states
  mobileScheduleToggleEl.querySelectorAll(".toggle-btn").forEach(btn => {
    btn.classList.remove("active");
  });
  button.classList.add("active");

  // Update visibility
  updateMobileViewVisibility();
});

// Handle window resize
window.addEventListener("resize", () => {
  updateMobileViewVisibility();
});

// Add touch feedback for mobile
document.addEventListener("touchstart", (event) => {
  const button = event.target.closest("button");
  if (button && !button.disabled) {
    button.style.transform = "scale(0.95)";
  }
});

document.addEventListener("touchend", (event) => {
  const button = event.target.closest("button");
  if (button && !button.disabled) {
    setTimeout(() => {
      button.style.transform = "";
    }, 100);
  }
});

// Prevent zoom on input focus for mobile
document.addEventListener("touchstart", (event) => {
  const input = event.target.closest("input");
  if (input && input.type === "number") {
    event.preventDefault();
    input.focus();
  }
});

renderAll();
