
import React, { useEffect, useState } from 'react';

// ==========================================
// API CONFIGURATION
// ==========================================

const API = 'http://localhost:8080';

function getCookie(name) {
  const prefix = `${name}=`;

  const cookie = document.cookie
    .split(';')
    .map(item => item.trim())
    .find(item => item.startsWith(prefix));

  return cookie
    ? decodeURIComponent(cookie.substring(prefix.length))
    : null;
}

async function api(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = new Headers(options.headers || {});

  headers.set('Accept', 'application/json');

  if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
    const csrfToken = getCookie('XSRF-TOKEN');

    if (!csrfToken) {
      throw new Error(
        'CSRF token missing. Refresh the page and sign in again.'
      );
    }

    headers.set('X-XSRF-TOKEN', csrfToken);
  }

  const response = await fetch(`${API}${path}`, {
    ...options,
    method,
    headers,
    credentials: 'include'
  });

  if (response.status === 401) {
    throw new Error('Please sign in again.');
  }

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';

  let result = null;

  const responseText = await response.text();

  if (responseText) {
    if (contentType.includes('application/json')) {
      try {
        result = JSON.parse(responseText);
      } catch {
        // Some error handlers/proxies may label a plain-text response as JSON.
        // Preserve the original message instead of throwing a JSON parse error.
        result = responseText;
      }
    } else {
      result = responseText;
    }
  }

  if (!response.ok) {
    const message =
      typeof result === 'string'
        ? result
        : result?.message ||
          result?.error ||
          result?.detail ||
          `Request failed with status ${response.status}`;

    const error = new Error(message);
    error.status = response.status;
    throw error;
  }

  return result;
}

// ==========================================
// MAIN APPLICATION
// ==========================================

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [loginBusy, setLoginBusy] = useState(false);
  const [loginError, setLoginError] = useState('');

  async function refresh() {
    try {
      // Ensure the CSRF cookie exists before the user chooses a login role.
      await api('/api/auth/csrf');
      const currentUser = await api('/api/auth/me');
      setUser(currentUser);
      setError('');
    } catch (e) {
      setUser(null);
      setError('');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    refresh();
  }, []);

  async function selectLoginRole(role) {
    setLoginBusy(true);
    setLoginError('');

    try {
      await api('/api/auth/select-role', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ role })
      });

      // The backend validates this choice against the Google account's
      // server-assigned role after OAuth completes.
      window.location.href = `${API}/oauth2/authorization/google`;
    } catch (e) {
      setLoginError(e.message || 'Unable to start Google sign-in.');
      setLoginBusy(false);
    }
  }

  async function logout() {
    try {
      await api('/logout', { method: 'POST' });
      window.location.href = '/';
    } catch (e) {
      setError(e.message);
    }
  }

  if (loading) {
    return (
      <main className="shell">
        <p>Loading Academic ERP...</p>
      </main>
    );
  }

  if (!user) {
    const queryError = new URLSearchParams(window.location.search).get('error');
    const roleMismatch = queryError === 'role_mismatch';

    return (
      <main className="shell">
        <section className="panel hero role-login">
          <div className="eyebrow">ACADEMIC ERP</div>
          <h1>Student Admission Portal</h1>
          <p className="muted">
            Choose your workspace to continue securely with Google.
          </p>

          {(loginError || error) && (
            <div className="alert error">{loginError || error}</div>
          )}

          {roleMismatch && (
            <div className="alert error">
              The Google account you selected is not authorized for that
              workspace. Choose the correct role and try again.
            </div>
          )}

          <h2 className="role-prompt">How would you like to sign in?</h2>

          <div className="role-options">
            <button
              type="button"
              className="role-option"
              disabled={loginBusy}
              onClick={() => selectLoginRole('STUDENT')}
            >
              <span className="role-icon" aria-hidden="true">🎓</span>
              <strong>Student</strong>
              <small>Apply for admission and view your admission details.</small>
              <span className="role-continue">
                {loginBusy ? 'Please wait...' : 'Continue with Google →'}
              </span>
            </button>

            <button
              type="button"
              className="role-option"
              disabled={loginBusy}
              onClick={() => selectLoginRole('ADMIN')}
            >
              <span className="role-icon" aria-hidden="true">🛡️</span>
              <strong>Administrator</strong>
              <small>Manage student admissions and academic records.</small>
              <span className="role-continue">
                {loginBusy ? 'Please wait...' : 'Continue with Google →'}
              </span>
            </button>
          </div>

          <small className="login-note">
            You will be redirected to Google to verify your account.
            Administrator access is granted only to approved email addresses.
          </small>
        </section>
      </main>
    );
  }

  const isAdmin =
    user.role === 'ADMIN' ||
    user.role === 'ROLE_ADMIN';

  return (
    <main className="shell">
      <header className="top">
        <div>
          <div className="eyebrow">ACADEMIC ERP</div>
          <h1>Student Admission</h1>
        </div>

        <div className="user">
          <span>
            {user.fullName}
            <small>{user.role}</small>
          </span>

          <button
            type="button"
            className="secondary"
            onClick={logout}
          >
            Logout
          </button>
        </div>
      </header>

      {error && (
        <div className="alert error">{error}</div>
      )}

      {isAdmin
        ? <AdminDashboard />
        : <UserDashboard user={user} />
      }
    </main>
  );
}

// ==========================================
// ADMIN DASHBOARD
// ==========================================

function AdminDashboard() {
  const [domains, setDomains] = useState([]);
  const [students, setStudents] = useState([]);

  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    domainId: ''
  });

  const [photo, setPhoto] = useState(null);

  const [editingStudent, setEditingStudent] = useState(null);

  const [editForm, setEditForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    domainId: ''
  });

  const [editPhoto, setEditPhoto] = useState(null);

  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const [busy, setBusy] = useState(false);
  const [editBusy, setEditBusy] = useState(false);
  const [loadingData, setLoadingData] = useState(true);
  const [actionId, setActionId] = useState(null);

  // ========================================
  // LOAD DOMAINS AND ALL STUDENTS
  // ========================================

  async function load() {
    setLoadingData(true);

    try {
      const [domainData, studentData] = await Promise.all([
        api('/api/domains'),
        api('/api/admin/students/all')
      ]);

      setDomains(Array.isArray(domainData) ? domainData : []);
      setStudents(Array.isArray(studentData) ? studentData : []);

      setError('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoadingData(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  // ========================================
  // CREATE FORM HANDLING
  // ========================================

  function change(e) {
    const { name, value } = e.target;

    setForm(previous => ({
      ...previous,
      [name]: value
    }));
  }

  function resetForm() {
    setForm({
      firstName: '',
      lastName: '',
      email: '',
      domainId: ''
    });

    setPhoto(null);

    const input = document.getElementById('photograph');

    if (input) {
      input.value = '';
    }
  }

  function validatePhoto(file) {
    if (!file) {
      throw new Error('Please upload a student photograph.');
    }

    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      throw new Error('Only JPEG, PNG and WebP images are allowed.');
    }

    if (file.size > 5 * 1024 * 1024) {
      throw new Error('Photograph must be 5 MB or smaller.');
    }
  }

  // ========================================
  // CREATE STUDENT
  // ========================================

  async function submit(e) {
    e.preventDefault();

    setError('');
    setMessage('');

    try {
      validatePhoto(photo);

      const data = new FormData();

      data.append('firstName', form.firstName.trim());
      data.append('lastName', form.lastName.trim());
      data.append('email', form.email.trim());
      data.append('domainId', form.domainId);
      data.append('photograph', photo);

      setBusy(true);

      const created = await api('/api/students', {
        method: 'POST',
        body: data
      });

      setMessage(
        `Admission created successfully. Roll number: ${created.rollNumber}. Admission year: ${created.admissionYear}`
      );

      resetForm();
      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  // ========================================
  // OPEN EDIT FORM
  // ========================================

  function startEdit(student) {
    if (!student.active) {
      return;
    }

    setEditingStudent(student);

    setEditForm({
      firstName: student.firstName,
      lastName: student.lastName,
      email: student.email,
      domainId: String(student.domainId)
    });

    setEditPhoto(null);
    setError('');
    setMessage('');
  }

  // ========================================
  // UPDATE STUDENT
  // ========================================

  async function updateStudent(e) {
    e.preventDefault();

    if (!editingStudent) return;

    setError('');
    setMessage('');

    if (
      !editForm.firstName.trim() ||
      !editForm.lastName.trim() ||
      !editForm.email.trim() ||
      !editForm.domainId
    ) {
      setError('Please complete all required fields.');
      return;
    }

    if (editPhoto) {
      try {
        validatePhoto(editPhoto);
      } catch (e) {
        setError(e.message);
        return;
      }
    }

    const data = new FormData();

    data.append('firstName', editForm.firstName.trim());
    data.append('lastName', editForm.lastName.trim());
    data.append('email', editForm.email.trim());
    data.append('domainId', editForm.domainId);

    if (editPhoto) {
      data.append('photograph', editPhoto);
    }

    setEditBusy(true);

    try {
      await api(`/api/students/${editingStudent.id}`, {
        method: 'PUT',
        body: data
      });

      setMessage('Student details updated successfully.');
      setEditingStudent(null);
      setEditPhoto(null);

      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setEditBusy(false);
    }
  }

  // ========================================
  // DELETE = MARK INACTIVE
  // ========================================

  async function deleteStudent(student) {
    if (!student.active) {
      return;
    }

    const confirmed = window.confirm(
      `Delete ${student.firstName} ${student.lastName}? The record will become Inactive and cannot be restored from this dashboard.`
    );

    if (!confirmed) return;

    setError('');
    setMessage('');
    setActionId(student.id);

    try {
      await api(`/api/students/${student.id}`, {
        method: 'DELETE'
      });

      setMessage(
        `${student.firstName} ${student.lastName} is now Inactive.`
      );

      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setActionId(null);
    }
  }

  // ========================================
  // STUDENT COUNTS
  // ========================================

  const activeCount = students.filter(
    student => student.active === true
  ).length;

  const inactiveCount = students.filter(
    student => student.active === false
  ).length;

  // ========================================
  // ADMIN UI
  // ========================================

  return (
    <>
      {/* CREATE ADMISSION */}

      <section className="panel">
        <div className="section-heading">
          <div>
            <div className="eyebrow">ADMIN WORKSPACE</div>
            <h2>Register a student</h2>
          </div>

          <span className="pill">ADMIN</span>
        </div>

        <p className="muted">
          The roll number and admission year are generated automatically.
        </p>

        {error && (
          <div className="alert error">{error}</div>
        )}

        {message && (
          <div className="alert success">{message}</div>
        )}

        <form onSubmit={submit} className="form-grid">
          <label>
            First name *

            <input
              name="firstName"
              value={form.firstName}
              onChange={change}
              maxLength="80"
              required
            />
          </label>

          <label>
            Last name *

            <input
              name="lastName"
              value={form.lastName}
              onChange={change}
              maxLength="80"
              required
            />
          </label>

          <label className="wide">
            Student email *

            <input
              type="email"
              name="email"
              value={form.email}
              onChange={change}
              maxLength="254"
              required
            />
          </label>

          <label className="wide">
            Academic domain *

            <select
              name="domainId"
              value={form.domainId}
              onChange={change}
              required
            >
              <option value="">Choose a domain</option>

              {domains.map(domain => (
                <option
                  key={domain.id}
                  value={String(domain.id)}
                >
                  {domain.name}
                </option>
              ))}
            </select>
          </label>

          <label className="wide">
            Photograph (JPEG, PNG or WebP; max 5 MB) *

            <input
              id="photograph"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={e => setPhoto(e.target.files?.[0] || null)}
              required
            />
          </label>

          <div className="wide">
            <button
              type="submit"
              disabled={busy || loadingData || domains.length === 0}
            >
              {busy ? 'Creating admission...' : 'Create admission'}
            </button>
          </div>
        </form>
      </section>

      {/* ALL STUDENTS TABLE */}

      <section className="panel">
        <div className="section-heading">
          <div>
            <div className="eyebrow">DATABASE RECORDS</div>
            <h2>All students</h2>
          </div>

          <button
            type="button"
            className="secondary"
            onClick={load}
            disabled={loadingData}
          >
            {loadingData ? 'Refreshing...' : 'Refresh'}
          </button>
        </div>

        {/* SUMMARY */}

        <div className="student-summary">
          <div className="summary-card">
            <strong>{students.length}</strong>
            <span>Total students</span>
          </div>

          <div className="summary-card">
            <strong className="active-number">{activeCount}</strong>
            <span>Active</span>
          </div>

          <div className="summary-card">
            <strong className="inactive-number">{inactiveCount}</strong>
            <span>Inactive</span>
          </div>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Roll number</th>
                <th>Student name</th>
                <th>Admission year</th>
                <th>Status</th>
                <th>Email</th>
                <th>Domain</th>
                <th>Action</th>
              </tr>
            </thead>

            <tbody>
              {students.map(student => (
                <tr key={student.id}>
                  <td>
                    <strong>{student.rollNumber}</strong>
                  </td>

                  <td>
                    {student.firstName} {student.lastName}
                  </td>

                  <td>
                    <strong>
                      {student.admissionYear ?? 'Not available'}
                    </strong>
                  </td>

                  <td>
                    <span
                      className={
                        student.active
                          ? 'status-badge status-active'
                          : 'status-badge status-inactive'
                      }
                    >
                      {student.active ? 'Active' : 'Inactive'}
                    </span>
                  </td>

                  <td>{student.email}</td>

                  <td>{student.domainName}</td>

                  {/* ACTIONS ONLY FOR ACTIVE STUDENTS */}

                  <td>
                    {student.active ? (
                      <div className="action-buttons">
                        <button
                          type="button"
                          className="edit-button small-button"
                          onClick={() => startEdit(student)}
                          disabled={actionId === student.id}
                        >
                          Edit
                        </button>

                        <button
                          type="button"
                          className="danger small-button"
                          onClick={() => deleteStudent(student)}
                          disabled={actionId === student.id}
                        >
                          {actionId === student.id
                            ? 'Deleting...'
                            : 'Delete'}
                        </button>
                      </div>
                    ) : (
                      <span className="muted">
                        No actions available
                      </span>
                    )}
                  </td>
                </tr>
              ))}

              {!loadingData && students.length === 0 && (
                <tr>
                  <td colSpan="7" className="empty">
                    No student admissions found.
                  </td>
                </tr>
              )}

              {loadingData && (
                <tr>
                  <td colSpan="7" className="empty">
                    Loading student records...
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      {/* EDIT STUDENT MODAL */}

      {editingStudent && (
        <div className="modal-overlay">
          <section className="panel edit-modal">
            <div className="section-heading">
              <div>
                <div className="eyebrow">ADMIN WORKSPACE</div>
                <h2>Edit student</h2>
              </div>

              <button
                type="button"
                className="secondary"
                onClick={() => setEditingStudent(null)}
              >
                Close
              </button>
            </div>

            <p className="muted">
              Roll number: <strong>{editingStudent.rollNumber}</strong>
              <br />
              Admission year: <strong>{editingStudent.admissionYear ?? 'Not available'}</strong>
              <br />
              The original roll number and admission year will not change.
            </p>

            {error && (
              <div className="alert error">{error}</div>
            )}

            <form onSubmit={updateStudent} className="form-grid">
              <label>
                First name *

                <input
                  value={editForm.firstName}
                  onChange={e =>
                    setEditForm(previous => ({
                      ...previous,
                      firstName: e.target.value
                    }))
                  }
                  maxLength="80"
                  required
                />
              </label>

              <label>
                Last name *

                <input
                  value={editForm.lastName}
                  onChange={e =>
                    setEditForm(previous => ({
                      ...previous,
                      lastName: e.target.value
                    }))
                  }
                  maxLength="80"
                  required
                />
              </label>

              <label className="wide">
                Student email *

                <input
                  type="email"
                  value={editForm.email}
                  onChange={e =>
                    setEditForm(previous => ({
                      ...previous,
                      email: e.target.value
                    }))
                  }
                  maxLength="254"
                  required
                />
              </label>

              <label className="wide">
                Academic domain *

                <select
                  value={editForm.domainId}
                  onChange={e =>
                    setEditForm(previous => ({
                      ...previous,
                      domainId: e.target.value
                    }))
                  }
                  required
                >
                  <option value="">Choose a domain</option>

                  {domains.map(domain => (
                    <option
                      key={domain.id}
                      value={String(domain.id)}
                    >
                      {domain.name}
                    </option>
                  ))}
                </select>
              </label>

              <label className="wide">
                Replace photograph (optional)

                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={e =>
                    setEditPhoto(e.target.files?.[0] || null)
                  }
                />

                <small>
                  Leave empty to keep the existing photograph.
                </small>
              </label>

              <div className="wide action-buttons">
                <button
                  type="submit"
                  disabled={editBusy}
                >
                  {editBusy ? 'Saving...' : 'Save Changes'}
                </button>

                <button
                  type="button"
                  className="secondary"
                  onClick={() => setEditingStudent(null)}
                >
                  Cancel
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </>
  );
}

// ==========================================
// NORMAL USER DASHBOARD
// ==========================================

function UserDashboard({ user }) {
  const [student, setStudent] = useState(null);
  const [studentPhotoUrl, setStudentPhotoUrl] = useState('');
  const [domains, setDomains] = useState([]);

  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    domainId: ''
  });

  const [photo, setPhoto] = useState(null);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [inactive, setInactive] = useState(false);

  // ========================================
  // LOAD DOMAINS AND CHECK ADMISSION
  // ========================================

  useEffect(() => {
    let cancelled = false;

    async function initialize() {
      try {
        const [domainResult, admissionResult] = await Promise.allSettled([
          api('/api/domains'),
          api('/api/students/me')
        ]);

        if (cancelled) return;

        if (domainResult.status === 'fulfilled') {
          setDomains(
            Array.isArray(domainResult.value)
              ? domainResult.value
              : []
          );
        } else {
          throw domainResult.reason;
        }

        if (admissionResult.status === 'fulfilled') {
          setStudent(admissionResult.value);
          setInactive(false);
        } else if (admissionResult.reason?.status === 404) {
          setStudent(null);
          setInactive(false);
          setError('');
        } else if (admissionResult.reason?.status === 410) {
          setStudent(null);
          setInactive(true);
          setError(
            'Your admission record is inactive. Please contact the administration.'
          );
        } else {
          throw admissionResult.reason;
        }
      } catch (e) {
        if (!cancelled) {
          setError(
            e.message || 'Unable to load admission information.'
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    initialize();

    return () => {
      cancelled = true;
    };
  }, []);

  // Load the authenticated student's private photograph.
  useEffect(() => {
    if (!student) {
      setStudentPhotoUrl('');
      return undefined;
    }
    let objectUrl = '';
    const controller = new AbortController();
    fetch(`${API}/api/students/me/photo`, {
      credentials: 'include',
      headers: { Accept: 'image/*' },
      signal: controller.signal
    })
      .then(response => {
        if (!response.ok) throw new Error('Photograph unavailable');
        return response.blob();
      })
      .then(blob => {
        if (!controller.signal.aborted) {
          objectUrl = URL.createObjectURL(blob);
          setStudentPhotoUrl(objectUrl);
        }
      })
      .catch(() => { if (!controller.signal.aborted) setStudentPhotoUrl(''); });
    return () => {
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [student]);

  // ========================================
  // FORM CHANGE
  // ========================================

  function change(e) {
    const { name, value } = e.target;

    setForm(previous => ({
      ...previous,
      [name]: value
    }));
  }

  // ========================================
  // PHOTO VALIDATION
  // ========================================

  function validatePhoto(file) {
    if (!file) {
      throw new Error('Please upload your photograph.');
    }

    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      throw new Error(
        'Only JPEG, PNG and WebP photographs are allowed.'
      );
    }

    if (file.size > 5 * 1024 * 1024) {
      throw new Error('Photograph must be 5 MB or smaller.');
    }
  }

  // ========================================
  // SUBMIT STUDENT ADMISSION
  // ========================================

  async function submitAdmission(e) {
    e.preventDefault();

    setError('');
    setMessage('');

    try {
      validatePhoto(photo);

      if (
        !form.firstName.trim() ||
        !form.lastName.trim() ||
        !form.domainId
      ) {
        throw new Error('Please complete all required fields.');
      }

      const data = new FormData();

      data.append('firstName', form.firstName.trim());
      data.append('lastName', form.lastName.trim());
      data.append('domainId', form.domainId);
      data.append('photograph', photo);

      setSubmitting(true);

      const created = await api('/api/students/me', {
        method: 'POST',
        body: data
      });

      setStudent(created);

      setMessage(
        `Admission submitted successfully. Your roll number is ${created.rollNumber}. Admission year: ${created.admissionYear}.`
      );

      setPhoto(null);
    } catch (e) {
      setError(
        e.message || 'Unable to submit your admission.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  // ========================================
  // LOADING
  // ========================================

  if (loading) {
    return (
      <section className="panel">
        <div className="eyebrow">STUDENT WORKSPACE</div>
        <h2>Checking your admission</h2>
        <p className="muted">Please wait...</p>
      </section>
    );
  }

  // ========================================
  // INACTIVE STUDENT
  // ========================================

  if (inactive) {
    return (
      <section className="panel">
        <div className="eyebrow">STUDENT WORKSPACE</div>
        <h2>Admission inactive</h2>

        <div className="alert error">
          {error}
        </div>

        <small>
          Signed in as {user.email}
        </small>
      </section>
    );
  }

  // ========================================
  // EXISTING ACTIVE STUDENT
  // ========================================

  if (student) {
    return (
      <section className="panel">
        <div className="eyebrow">STUDENT WORKSPACE</div>
        <h2>My admission details</h2>

        {message && (
          <div className="alert success">
            {message}
          </div>
        )}

        <div className="profile">
          <div className="student-profile-header">
            {studentPhotoUrl ? (
              <img className="student-profile-photo" src={studentPhotoUrl}
                   alt={`${student.firstName} ${student.lastName}`} />
            ) : (
              <div className="student-profile-photo student-profile-photo-placeholder"
                   aria-label="Student photograph unavailable">
                {student.firstName?.[0]}{student.lastName?.[0]}
              </div>
            )}
            <div>
              <h3>{student.firstName} {student.lastName}</h3>
              <small>{student.rollNumber}</small>
            </div>
          </div>
          <p>
            <b>Roll number:</b> {student.rollNumber}
          </p>

          <p>
            <b>Name:</b> {student.firstName} {student.lastName}
          </p>

          <p>
            <b>Email:</b> {student.email}
          </p>

          <p>
            <b>Academic domain:</b> {student.domainName}
          </p>

          <p>
            <b>Admission year:</b>{' '}
            {student.admissionYear ?? 'Not available'}
          </p>

          <p>
            <b>Status:</b>{' '}
            <span className="status-badge status-active">
              Active
            </span>
          </p>
        </div>

        <small>
          Signed in as {user.email}
        </small>
      </section>
    );
  }

  // ========================================
  // NEW STUDENT APPLICATION FORM
  // ========================================

  return (
    <section className="panel">
      <div className="eyebrow">NEW STUDENT APPLICATION</div>

      <h2>Complete your admission</h2>

      <p className="muted">
        Your Google account is verified. Complete the form below to register.
      </p>

      <div className="alert success">
        Signed in with Google: {user.email}
      </div>

      {error && (
        <div className="alert error">
          {error}
        </div>
      )}

      <form
        onSubmit={submitAdmission}
        className="form-grid"
      >
        <label>
          First name *

          <input
            name="firstName"
            value={form.firstName}
            onChange={change}
            maxLength="80"
            required
          />
        </label>

        <label>
          Last name *

          <input
            name="lastName"
            value={form.lastName}
            onChange={change}
            maxLength="80"
            required
          />
        </label>

        <label className="wide">
          Google email

          <input
            type="email"
            value={user.email || ''}
            disabled
          />

          <small>
            Your email is taken directly from your authenticated Google account.
          </small>
        </label>

        <label className="wide">
          Academic domain *

          <select
            name="domainId"
            value={form.domainId}
            onChange={change}
            required
          >
            <option value="">Choose a domain</option>

            {domains.map(domain => (
              <option
                key={domain.id}
                value={String(domain.id)}
              >
                {domain.name}
              </option>
            ))}
          </select>
        </label>

        <label className="wide">
          Photograph (JPEG, PNG or WebP; max 5 MB) *

          <input
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onChange={e =>
              setPhoto(e.target.files?.[0] || null)
            }
            required
          />
        </label>

        <div className="wide">
          <button
            type="submit"
            disabled={submitting || domains.length === 0}
          >
            {submitting
              ? 'Submitting admission...'
              : 'Submit admission'}
          </button>
        </div>
      </form>

      <small>
        Signed in as {user.email}
      </small>
    </section>
  );
}
