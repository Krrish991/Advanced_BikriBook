import { useCallback, useEffect, useMemo, useState } from "react";
import "./App.css";
import GoogleButton from "./GoogleButton";

const API = import.meta.env.VITE_API_URL || "http://localhost:8081";
const QUANTITY_WARNING = "Please select item quantity first before saving the order.";
const businessDateToday = () => {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata", year: "numeric", month: "2-digit", day: "2-digit",
  }).formatToParts(new Date());
  const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
  return `${values.year}-${values.month}-${values.day}`;
};
const selectedDateFromUrl = () => {
  const value = new URLSearchParams(location.search).get("date");
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return businessDateToday();
  const parsed = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value
    ? value : businessDateToday();
};
const isStrongPassword = (value = "") => value.length >= 8 && /[A-Z]/.test(value) && /[a-z]/.test(value) && /[0-9]/.test(value) && /[^A-Za-z0-9\s]/.test(value);
function passwordInput(name, placeholder, visible, setVisible) {
  return <div className="password-input-wrap"><input name={name} type={visible[name] ? "text" : "password"} placeholder={placeholder} required autoComplete={name === "password" ? "new-password" : "new-password"} /><button type="button" className="password-toggle" aria-label={visible[name] ? "Hide password" : "Show password"} onClick={() => setVisible({ ...visible, [name]: !visible[name] })}>{visible[name] ? "Hide" : "Show"}</button></div>;
}
function PasswordRules() {
  return <ul className="password-rules"><li>At least 8 characters</li><li>Uppercase and lowercase letters</li><li>At least one number and one special character</li></ul>;
}
async function request(path, options = {}) {
  const token = localStorage.getItem("bikribook-token");
  const res = await fetch(`${API}${path}`, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  });
  const text = await res.text();
  let data;
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { message: text };
  }
  if (!res.ok) {
    if (res.status === 401) {
      localStorage.removeItem("bikribook-token");
      if (location.pathname === "/dashboard") location.href = "/auth";
    }
    const error = new Error(
      data.message || Object.values(data).join(", ") || "Request failed",
    );
    error.status = res.status;
    throw error;
  }
  return data;
}
function App() {
  const [route, setRoute] = useState(location.pathname),
    [token, setToken] = useState(localStorage.getItem("bikribook-token"));
  const [notice, setNotice] = useState(""),
    [noticeType, setNoticeType] = useState("info"),
    [busy, setBusy] = useState(false),
    [userName, setUserName] = useState("");
  const [menu, setMenu] = useState([]),
    [sales, setSales] = useState([]),
    [profile, setProfile] = useState(null);
  const [paymentSummary, setPaymentSummary] = useState({ cashSales: 0, onlineSales: 0, combinedSales: 0 });
  const [profileStatus, setProfileStatus] = useState("loading");
  const [profileError, setProfileError] = useState("");
  const [date, setDate] = useState(selectedDateFromUrl),
    [quantities, setQuantities] = useState({}),
    [editing, setEditing] = useState(null);
  const [paymentMode, setPaymentMode] = useState("");
  const pastSalesReadOnly = date < businessDateToday();
  const showNotice = (message, type = "error") => {
    setNoticeType(type);
    setNotice(message);
  };
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [visiblePasswords, setVisiblePasswords] = useState({});
  const clearAuthForm = () => {
    setForm({ name: "", email: "", password: "", confirmPassword: "", businessName: "", ownerName: "", securityQuestion: "", securityAnswer: "" });
    setVisiblePasswords({});
  };
  const [recovery, setRecovery] = useState({ step: "email", email: "", question: "", questionKey: "", resetToken: "", googleCredential: "" });
  const go = (path) => {
    history.pushState({}, "", path);
    setRoute(path);
    setNotice("");
  };
  const onGoogleCredential = useCallback(async (credential) => {
    setBusy(true); setNotice("");
    try {
      const d = await request("/api/auth/google", { method: "POST", body: JSON.stringify({ credential }) });
      setProfile(null); setProfileStatus("loading"); setProfileError("");
      localStorage.setItem("bikribook-token", d.token); setToken(d.token); setUserName(d.user.name); go("/dashboard");
    } catch (e) { showNotice(e.message); }
    finally { setBusy(false); }
  }, []);
  const onGoogleRecoveryCredential = useCallback((credential) => {
    setRecovery((current) => ({ ...current, step: "google-password", googleCredential: credential }));
    setNotice("");
  }, []);
  useEffect(() => {
    const pop = () => { setRoute(location.pathname); setDate(selectedDateFromUrl()); };
    addEventListener("popstate", pop);
    return () => removeEventListener("popstate", pop);
  }, []);
  const load = useCallback(async () => {
    if (!token) return;
    try {
      const [m, s, paymentTotals] = await Promise.all([
        request("/api/menu-items"),
        request(`/api/sales?date=${date}`),
        request(`/api/sales/summary?date=${date}`),
      ]);
      setMenu(m);
      setSales(s.sales || s);
      setPaymentSummary(paymentTotals);
    } catch (e) {
      if (!e.message.includes("404")) showNotice(e.message);
    }
  }, [token, date]);
  const loadProfile = useCallback(async () => {
    if (!token) return;
    setProfileStatus("loading");
    setProfileError("");
    try {
      const result = await request("/api/business-profile");
      if (!result || typeof result !== "object" || Array.isArray(result) ||
          typeof result.businessName !== "string" || !result.businessName.trim() ||
          typeof result.ownerName !== "string" || !result.ownerName.trim()) {
        throw new Error("The business profile response was not valid.");
      }
      setProfile(result);
      setProfileStatus("exists");
    } catch (e) {
      setProfile(null);
      if (e.status === 404) {
        setProfileStatus("missing");
      } else {
        setProfileStatus("error");
        setProfileError(e.message || "Could not load the business profile.");
      }
    }
  }, [token]);
  useEffect(() => {
    if (route === "/dashboard" && token) {
      const id = setTimeout(() => load(), 0);
      return () => clearTimeout(id);
    }
  }, [route, token, load]);
  useEffect(() => {
    if (route === "/dashboard" && token) {
      const id = setTimeout(() => loadProfile(), 0);
      return () => clearTimeout(id);
    }
  }, [route, token, loadProfile]);
  const summary = useMemo(() => {
    const rows = new Map();
    sales.forEach((s) =>
      (s.items || []).forEach((i) => {
        const key = `${i.itemName}-${i.rate}`;
        const v = rows.get(key) || {
          name: i.itemName,
          rate: i.rate,
          quantity: 0,
          total: 0,
        };
        v.quantity += i.quantity;
        v.total += Number(i.subtotal);
        rows.set(key, v);
      }),
    );
    return [...rows.values()];
  }, [sales]);
  const total = sales.reduce((n, s) => n + Number(s.total || 0), 0);
  async function submitAuth(e, mode) {
    e.preventDefault();
    if (mode === "register") {
      if (form.password !== form.confirmPassword) { showNotice("Passwords do not match"); return; }
      if (!isStrongPassword(form.password)) { showNotice("Use at least 8 characters with uppercase, lowercase, a number, and a special character."); return; }
      if (!form.securityQuestion || !form.securityAnswer?.trim()) { showNotice("Choose a security question and enter its answer."); return; }
    }
    setBusy(true);
    setNotice("");
    try {
      if (mode === "register") {
        await request("/api/auth/register", {
          method: "POST",
          body: JSON.stringify(form),
        });
        clearAuthForm();
        go("/auth");
        showNotice("Account created. Please sign in.", "success");
      } else {
        const d = await request("/api/auth/login", {
          method: "POST",
          body: JSON.stringify(form),
        });
        setProfile(null);
        setProfileStatus("loading");
        setProfileError("");
        localStorage.setItem("bikribook-token", d.token);
        setToken(d.token);
        setUserName(d.user.name);
        go("/dashboard");
      }
    } catch (e2) {
      showNotice(e2.message);
    } finally {
      setBusy(false);
    }
  }
  async function saveMenu(e) {
    e.preventDefault();
    const body = {
      name: e.currentTarget.name.value,
      price: Number(e.currentTarget.price.value),
      description: e.currentTarget.description.value,
      active: true,
    };
    try {
      await request(
        editing ? `/api/menu-items/${editing}` : "/api/menu-items",
        { method: editing ? "PUT" : "POST", body: JSON.stringify(body) },
      );
      setEditing(null);
      e.currentTarget.reset();
      await load();
      showNotice("Menu item saved", "success");
    } catch (e2) {
      showNotice(e2.message);
    }
  }
  async function placeOrder() {
    if (pastSalesReadOnly) {
      showNotice("Past sales are read-only. You cannot modify historical orders.");
      return;
    }
    const items = menu
      .filter((x) => quantities[x.id] > 0)
      .map((x) => ({
        itemName: x.name,
        quantity: quantities[x.id],
        rate: x.price,
      }));
    if (!items.length) {
      showNotice(QUANTITY_WARNING);
      return;
    }
    if (!paymentMode) {
      showNotice("Select Cash or Online before saving the order.");
      return;
    }
    const orderTotal = items.reduce((sum, item) => sum + item.rate * item.quantity, 0);
    if (!Number.isFinite(orderTotal) || orderTotal <= 0) {
      showNotice("Order total must be greater than zero.");
      return;
    }
    try {
      await request("/api/sales", {
        method: "POST",
        body: JSON.stringify({ items, paymentMode, date }),
      });
      setQuantities({});
      setPaymentMode("");
      await load();
      showNotice("Order recorded", "success");
    } catch (e) {
      showNotice(e.message);
    }
  }
  function changeOrderQuantity(itemId, change) {
    const quantity = Math.max(0, (quantities[itemId] || 0) + change);
    setQuantities((current) => ({ ...current, [itemId]: quantity }));
    if (quantity > 0 && notice === QUANTITY_WARNING) setNotice("");
  }
  const field = (key, placeholder, type = "text", required = true) => (
    <input
      name={key}
      required={required}
      type={type === "password" && visiblePasswords[key] ? "text" : type}
      placeholder={placeholder}
      autoComplete={key === "email" ? (route === "/register" ? "email" : "username") : key === "password" ? (route === "/register" ? "new-password" : "current-password") : key === "confirmPassword" ? "new-password" : "off"}
      value={form[key]}
      onChange={(e) => setForm({ ...form, [key]: e.target.value })}
    />
  );
  const passwordField = (key, placeholder) => (
    <div className="password-input-wrap">
      {field(key, placeholder, "password")}
      <button type="button" className="password-toggle" aria-label={visiblePasswords[key] ? "Hide password" : "Show password"} onClick={() => setVisiblePasswords({ ...visiblePasswords, [key]: !visiblePasswords[key] })}>{visiblePasswords[key] ? "Hide" : "Show"}</button>
    </div>
  );
  if (route === "/dashboard" && token)
    return (
      <main className="app-shell">
        <header className="topbar">
          <a
            className="brand"
            href="/"
            onClick={(e) => {
              e.preventDefault();
              go("/");
            }}
          >
            <span className="brand-mark">B</span>BikriBook
          </a>
          <div className="user-area">
            <span>{profile?.businessName || "Your business"}</span>
            <button
              className="button ghost"
              onClick={() => {
                localStorage.removeItem("bikribook-token");
                setToken(null);
                clearAuthForm();
                setNotice("");
                setProfile(null);
                setProfileStatus("loading");
                setProfileError("");
                go("/auth");
              }}
            >
              Sign Out
            </button>
          </div>
        </header>
        {profile?.businessName && (
          <div className="business-name" aria-live="polite">
            {profile.businessName}
          </div>
        )}
        <section className="welcome">
          <div>
            <span className="eyebrow">YOUR BUSINESS, AT A GLANCE</span>
            <h1>Good day{userName ? `, ${userName.split(" ")[0]}` : ""}.</h1>
            <p>Keep your menu, orders, and daily sales in one simple place.</p>
          </div>
          <label className="date-control">
            Sales date
            <input
              type="date"
              value={date}
              required
              onChange={(e) => {
                const selected = e.target.value;
                setDate(selected);
                history.replaceState({}, "", `${location.pathname}?date=${selected}`);
                setQuantities({});
                setPaymentMode("");
              }}
            />
          </label>
        </section>
        {pastSalesReadOnly && <div className="notice notice--error" role="alert">Past sales are read-only. You cannot modify historical orders.</div>}
        {notice && <div className={`notice notice--${noticeType}`} role={noticeType === "error" ? "alert" : "status"}>{notice}</div>}
        <div className="stats">
          <article className="stat-card accent-card">
            <span>
              Sales on{" "}
              {new Date(`${date}T12:00:00`).toLocaleDateString("en-IN", {
                day: "numeric",
                month: "short",
              })}
            </span>
            <strong>₹{total.toFixed(2)}</strong>
            <small>
              {sales.length} {sales.length === 1 ? "order" : "orders"}
            </small>
          </article>
          <article className="stat-card">
            <span>Menu items</span>
            <strong>{menu.length}</strong>
            <small>Ready to add to an order</small>
          </article>
          <article className="stat-card">
            <span>Items sold</span>
            <strong>{summary.reduce((n, x) => n + x.quantity, 0)}</strong>
            <small>Units across today’s sales</small>
          </article>
        </div>
        <section className="payment-summary" aria-label="Sales by payment mode">
          <div><span>Cash sales</span><strong>₹{Number(paymentSummary.cashSales || 0).toFixed(2)}</strong></div>
          <div><span>Online sales</span><strong>₹{Number(paymentSummary.onlineSales || 0).toFixed(2)}</strong></div>
          <div><span>Combined total sales</span><strong>₹{Number(paymentSummary.combinedSales || 0).toFixed(2)}</strong></div>
        </section>
       
        {profileStatus === "loading" && <div className="notice notice--info">Loading business profile…</div>}
        {profileStatus === "error" && <div className="notice notice--error" role="alert">{profileError}</div>}
        <div className="content-grid">
          <section className="panel">
            <div className="panel-heading">
              <div>
                <span className="eyebrow">YOUR CATALOG</span>
                <h2>Menu management</h2>
              </div>
              <span className="count-pill">{menu.length} items</span>
            </div>
            <form className="menu-form" onSubmit={saveMenu}>
              <input
                name="name"
                placeholder="Item name"
                defaultValue={
                  editing ? menu.find((x) => x.id === editing)?.name : ""
                }
                required
              />
              <input
                name="price"
                type="number"
                min="0.01"
                step="0.01"
                placeholder="Price ₹"
                defaultValue={
                  editing ? menu.find((x) => x.id === editing)?.price : ""
                }
                required
              />
              <input
                name="description"
                placeholder="Description (optional)"
                defaultValue={
                  editing ? menu.find((x) => x.id === editing)?.description : ""
                }
              />
              <button className="button primary">
                {editing ? "Update item" : "Add item"}
              </button>
              {editing && (
                <button
                  className="button ghost"
                  type="button"
                  onClick={() => setEditing(null)}
                >
                  Cancel
                </button>
              )}
            </form>
            <div className="menu-list">
              {menu.length ? (
                menu.map((item) => (
                  <div className="menu-row" key={item.id}>
                    <div className="dish-icon">✳</div>
                    <div className="dish-info">
                      <b>{item.name}</b>
                      <small>{item.description || "Menu item"}</small>
                    </div>
                    <strong>₹{Number(item.price).toFixed(2)}</strong>
                    <button
                      className="icon-button"
                      aria-label="Edit item"
                      onClick={() => {
                        setEditing(item.id);
                        document.querySelector(".menu-form input")?.focus();
                      }}
                    >
                      ✎
                    </button>
                    <button
                      className="icon-button danger"
                      aria-label="Delete item"
                      onClick={async () => {
                        if (confirm(`Delete ${item.name}?`)) {
                          try {
                            await request(`/api/menu-items/${item.id}`, {
                              method: "DELETE",
                            });
                            await load();
                          } catch (e) {
                            showNotice(e.message);
                          }
                        }
                      }}
                    >
                      ×
                    </button>
                  </div>
                ))
              ) : (
                <div className="empty-state">
                  <span>✳</span>
                  <b>Your menu starts here</b>
                  <small>
                    Add your first item above to begin taking orders.
                  </small>
                </div>
              )}
            </div>
          </section>
          {!pastSalesReadOnly && <section className="panel order-panel">
            <div className="panel-heading">
              <div>
                <span className="eyebrow">NEW TRANSACTION</span>
                <h2>Build an order</h2>
              </div>
            </div>
            {menu.filter((x) => x.active !== false).length ? (
              <>
                <div className="order-list">
                  {menu
                    .filter((x) => x.active !== false)
                    .map((x) => (
                      <div className="order-row" key={x.id}>
                        <div className="dish-info">
                          <b>{x.name}</b>
                          <small>₹{Number(x.price).toFixed(2)} each</small>
                        </div>
                        <div className="quantity">
                          <button
                            onClick={() =>
                              changeOrderQuantity(x.id, -1)
                            }
                          >
                            −
                          </button>
                          <b>{quantities[x.id] || 0}</b>
                          <button
                            onClick={() =>
                              changeOrderQuantity(x.id, 1)
                            }
                          >
                            +
                          </button>
                        </div>
                      </div>
                    ))}
                </div>
                <div className="order-footer">
                  <span>
                    Order total
                    <strong>
                      ₹
                      {menu
                        .reduce(
                          (n, x) =>
                            n + (quantities[x.id] || 0) * Number(x.price),
                          0,
                        )
                        .toFixed(2)}
                    </strong>
                  </span>
                  <div className="order-actions">
                    <fieldset className="payment-picker">
                      <legend>Mode of payment</legend>
                      <button type="button" className={`payment-option ${paymentMode === "CASH" ? "selected" : ""}`} aria-pressed={paymentMode === "CASH"} onClick={() => setPaymentMode("CASH")}>
                        <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="6" width="18" height="12" rx="2"/><circle cx="12" cy="12" r="2.5"/><path d="M6 9h.01M18 15h.01"/></svg>Cash
                      </button>
                      <button type="button" className={`payment-option ${paymentMode === "ONLINE" ? "selected" : ""}`} aria-pressed={paymentMode === "ONLINE"} onClick={() => setPaymentMode("ONLINE")}>
                        <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="6" y="2.5" width="12" height="19" rx="2.5"/><path d="M10 5h4M11 18.5h2"/></svg>Online
                      </button>
                    </fieldset>
                    <button className="button primary" onClick={placeOrder}>
                      Save order <span>→</span>
                    </button>
                  </div>
                </div>
              </>
            ) : (
              <div className="empty-state">
                <span>+</span>
                <b>Nothing to order yet</b>
                <small>Add menu items to see them here.</small>
              </div>
            )}
          </section>}
        </div>
        <section className="panel sales-panel">
          <div className="panel-heading">
            <div>
              <span className="eyebrow">DAILY BREAKDOWN</span>
              <h2>What’s selling</h2>
            </div>
            <span className="count-pill">{summary.length} items</span>
          </div>
          {summary.length ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Item</th>
                    <th>Rate</th>
                    <th>Quantity sold</th>
                    <th>Sales</th>
                  </tr>
                </thead>
                <tbody>
                  {summary.map((x) => (
                    <tr key={`${x.name}-${x.rate}`}>
                      <td>
                        <b>{x.name}</b>
                      </td>
                      <td>₹{Number(x.rate).toFixed(2)}</td>
                      <td>{x.quantity}</td>
                      <td className="amount">₹{x.total.toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="empty-state compact">
              <span>◷</span>
              <b>No sales for this date</b>
              <small>Saved orders will show up here.</small>
            </div>
          )}
        </section>
        <footer className="footer">
          BikriBook <span>Simple tools for everyday business.</span>
        </footer>
      </main>
    );
  if (route === "/forgot-password")
    return (
      <div className="auth-layout recovery-layout"><div className="auth-main"><div className="auth-card recovery-card">
        <a className="brand" href="/" onClick={(e) => { e.preventDefault(); go("/"); }}><span className="brand-mark">B</span>BikriBook</a>
        <span className="eyebrow">ACCOUNT RECOVERY</span><h1>Reset your password</h1>
        <p className="auth-copy">{recovery.step === "email" ? "Enter your registered email to find your recovery question, or continue with Google." : recovery.step === "answer" ? `Recovery for ${recovery.email}` : recovery.step === "google-password" ? "Choose a new password for your verified Google account." : "Your answer is verified. Choose a strong new password."}</p>
        {recovery.step === "email" && <GoogleButton text="continue_with" onCredential={onGoogleRecoveryCredential} disabled={busy} />}
        <form onSubmit={async (e) => {
          e.preventDefault(); const f = new FormData(e.currentTarget);
          try {
            if (recovery.step === "email") {
              const email = String(f.get("email")).trim();
              const result = await request("/api/password-reset/request", { method: "POST", body: JSON.stringify({ email }) });
              if (!result.available) throw new Error("We couldn't start recovery for that email. Check the address or contact support.");
              setRecovery({ ...recovery, step: "answer", email: result.email, question: result.question, questionKey: result.questionKey }); setNotice("");
            } else if (recovery.step === "answer") {
              const result = await request("/api/password-reset/verify", { method: "POST", body: JSON.stringify({ email: recovery.email, answer: f.get("answer") }) });
              setRecovery({ ...recovery, step: "password", resetToken: result.resetToken }); setNotice("");
            } else if (recovery.step === "google-password") {
              const password = String(f.get("password") || ""), confirmPassword = String(f.get("confirmPassword") || "");
              if (!isStrongPassword(password)) throw new Error("Use at least 8 characters with uppercase, lowercase, a number, and a special character.");
              if (password !== confirmPassword) throw new Error("Passwords do not match.");
              await request("/api/auth/google/set-password", { method: "POST", body: JSON.stringify({ credential: recovery.googleCredential, password, confirmPassword }) });
              setRecovery({ step: "email", email: "", question: "", questionKey: "", resetToken: "", googleCredential: "" }); showNotice("Password updated. You can sign in now.", "success");
            } else {
              const password = String(f.get("password") || ""), confirmPassword = String(f.get("confirmPassword") || "");
              if (!isStrongPassword(password)) throw new Error("Use at least 8 characters with uppercase, lowercase, a number, and a special character.");
              if (password !== confirmPassword) throw new Error("Passwords do not match.");
              await request("/api/password-reset/reset", { method: "POST", body: JSON.stringify({ resetToken: recovery.resetToken, password, confirmPassword }) });
              setRecovery({ step: "email", email: "", question: "", questionKey: "", resetToken: "" }); showNotice("Password updated. You can sign in now.", "success");
            }
          } catch (err) { showNotice(err.message); }
        }}>
          {recovery.step === "email" && <><label>Email address</label><input name="email" type="email" placeholder="you@business.com" required /></>}
          {recovery.step === "answer" && <><label>Email address</label><input value={recovery.email} readOnly /><label>{recovery.question}</label><input name="answer" autoComplete="off" required /></>}
          {(recovery.step === "password" || recovery.step === "google-password") && <><label>New password</label>{passwordInput("password", "Create a strong password", visiblePasswords, setVisiblePasswords)}<PasswordRules /><label>Confirm Password</label>{passwordInput("confirmPassword", "Re-enter your password", visiblePasswords, setVisiblePasswords)}</>}
          {recovery.step !== "email" && <button type="button" className="text-button" onClick={() => { setRecovery({ ...recovery, step: recovery.step === "password" ? "answer" : "email", resetToken: "" }); setNotice(""); }}>Back</button>}
          {recovery.step !== "google-password" && <button className="button primary full">{recovery.step === "email" ? "Continue" : recovery.step === "answer" ? "Verify answer" : "Reset password"}</button>}
          {recovery.step === "google-password" && <button className="button primary full">Set new password</button>}
        </form>
        {notice && <p className={`notice notice--${noticeType}`} role={noticeType === "error" ? "alert" : "status"}>{notice}</p>}
        <button className="text-button" onClick={() => go("/auth")}>← Back to sign in</button>
      </div></div></div>
    );  if (route === "/register" || route === "/auth")
    return (
      <div className="auth-layout">
        <div className="auth-aside">
          <a
            className="brand light"
            href="/"
            onClick={(e) => {
              e.preventDefault();
              go("/");
            }}
          >
            <span className="brand-mark">B</span>BikriBook
          </a>
          <div className="aside-copy">
            <span className="eyebrow">MADE FOR SMALL BUSINESS</span>
            <h2>A clearer view of your day.</h2>
            <p>
              Keep orders moving and know what your business earns, all from one
              calm workspace.
            </p>
            <div className="aside-note">
              <span>✳</span>
              <div>
                <b>Everything in its place</b>
                <small>Your menu, daily orders, and sales summary.</small>
              </div>
            </div>
          </div>
          <div className="aside-footer">A little more clarity, every day.</div>
        </div>
        <div className="auth-main">
          <div className="auth-card">
            <a
              className="brand mobile-brand"
              href="/"
              onClick={(e) => {
                e.preventDefault();
                go("/");
              }}
            >
              <span className="brand-mark">B</span>BikriBook
            </a>
            <span className="eyebrow">
              {route === "/register" ? "GET STARTED" : "WELCOME BACK"}
            </span>
            <h1>
              {route === "/register"
                ? "Sign Up"
                : "Sign In to Your Business"}
            </h1>
            <p className="auth-copy">
              {route === "/register"
                ? "Start keeping your business organized."
                : "Your business is right where you left it."}
            </p>
            <form
              autoComplete="off"
              onSubmit={(e) =>
                submitAuth(e, route === "/register" ? "register" : "login")
              }
            >
              {route === "/register" && (
                <>
                  <label>Your name</label>
                  {field("name", "e.g. Asha Patel")}
                  <h2>Business Details</h2>
                  <label>Business Name</label>
                  {field("businessName", "e.g. Asha's Kitchen")}
                  <label>Owner Name</label>
                  {field("ownerName", "e.g. Asha Patel")}
                </>
              )}
              <label>Email address</label>
              {field("email", "you@business.com", "email")}
              <div className="password-label">
                <label>Password</label>
                {route !== "/register" && (
                  <button
                    type="button"
                    className="text-button"
                    onClick={() => go("/forgot-password")}
                  >
                    Forgot Password?
                  </button>
                )}
              </div>
              {route === "/register" ? <>{passwordField("password", "Create a strong password")}<PasswordRules /><label>Confirm Password</label>{passwordField("confirmPassword", "Re-enter your password")}<label>Security Question</label><select name="securityQuestion" value={form.securityQuestion || ""} onChange={(e) => setForm({ ...form, securityQuestion: e.target.value })} required><option value="">Choose a security question</option><option value="first_school">What was the name of your first school?</option><option value="birth_city">In which city were you born?</option><option value="mother_name">What is your mother's name?</option><option value="first_pet">What was the name of your first pet?</option></select><label>Security Answer</label><input name="securityAnswer" autoComplete="off" value={form.securityAnswer || ""} onChange={(e) => setForm({ ...form, securityAnswer: e.target.value })} required /></> : passwordField("password", "Password")}
              <button className="button primary full" disabled={busy}>
                {busy
                  ? "Please wait…"
                  : route === "/register"
                    ? "Sign Up"
                    : "Sign In"}{" "}
                <span>→</span>
              </button>
            </form>
            <div className="google-divider"><span>or</span></div>
            <GoogleButton text={route === "/register" ? "signup_with" : "signin_with"} onCredential={onGoogleCredential} disabled={busy} />
            {notice && <p className={`notice notice--${noticeType}`} role={noticeType === "error" ? "alert" : "status"}>{notice}</p>}
            <p className="switch-auth">
              {route === "/register"
                ? "Already have an account?"
                : "New to BikriBook?"}{" "}
              <button
                className="text-button"
                onClick={() => {
                  clearAuthForm();
                  go(route === "/register" ? "/auth" : "/register");
                }}
              >
                {route === "/register" ? "Sign In" : "Sign Up"}
              </button>
            </p>
            <p className="privacy-note">
              Your business data is private and secure.
            </p>
          </div>
          <div className="auth-bottom">
            © 2026 BikriBook <span>Built for the way you work.</span>
          </div>
        </div>
      </div>
    );
  return (
    <div className="landing">
      <header className="topbar">
        <a
          className="brand"
          href="/"
          onClick={(e) => {
            e.preventDefault();
            go("/");
          }}
        >
          <span className="brand-mark">B</span>BikriBook
        </a>
        <div className="user-area">
          <button className="button ghost" onClick={() => go("/auth")}>
            Sign In
          </button>
          <button className="button primary" onClick={() => go("/register")}>
            Get started <span>→</span>
          </button>
        </div>
      </header>
      <section className="hero">
        <div className="hero-copy">
          <span className="eyebrow">
            <i></i> LESS GUESSING. MORE GROWING.
          </span>
          <h1>
            Run your business
            <br />
            with <em>a little more</em>
            <br />
            clarity.
          </h1>
          <p>
            One simple place for your menu, orders, and daily sales. So you can
            spend less time keeping track and more time moving forward.
          </p>
          <button
            className="button primary hero-button"
            onClick={() => go("/register")}
          >
            Start for free <span>→</span>
          </button>
          <div className="hero-proof">
            <div className="avatar-stack">
              <span>A</span>
              <span>R</span>
              <span>M</span>
              <b>+</b>
            </div>
            <small>
              Made for the people
              <br />
              who make it all happen.
            </small>
          </div>
        </div>
        <div className="hero-art">
          <div className="art-halo"></div>
          <div className="preview-card">
            <div className="preview-head">
              <span>
                <i></i> TODAY’S OVERVIEW
              </span>
              <span className="preview-dots">•••</span>
            </div>
            <small className="preview-date">Wednesday, 5 December</small>
            <div className="preview-total">
              <div>
                <small>Total sales</small>
                <b>
                  ₹8,450<span>.00</span>
                </b>
              </div>
              <span className="trend">↗ 12.8%</span>
            </div>
            <div className="sparkline">
              <svg viewBox="0 0 420 104" preserveAspectRatio="none">
                <defs>
                  <linearGradient id="fill" x1="0" x2="0" y1="0" y2="1">
                    <stop offset="0" stopColor="#79a586" stopOpacity=".24" />
                    <stop offset="1" stopColor="#79a586" stopOpacity="0" />
                  </linearGradient>
                </defs>
                <path
                  d="M0 77 C32 71 36 42 73 54 S116 79 143 61 S177 68 207 43 S248 53 274 35 S308 51 335 29 S372 39 420 7 V104 H0Z"
                  fill="url(#fill)"
                />
                <path
                  d="M0 77 C32 71 36 42 73 54 S116 79 143 61 S177 68 207 43 S248 53 274 35 S308 51 335 29 S372 39 420 7"
                  fill="none"
                  stroke="#638a70"
                  strokeWidth="2.5"
                />
              </svg>
              <div className="chart-labels">
                <span>9 am</span>
                <span>12 pm</span>
                <span>3 pm</span>
                <span>6 pm</span>
              </div>
            </div>
            <div className="preview-divider"></div>
            <div className="preview-items">
              <span>TOP SELLER</span>
              <div>
                <span className="food-dot">✳</span>
                <b>Masala chai</b>
                <small>24 cups</small>
                <strong>₹1,440</strong>
              </div>
              <div>
                <span className="food-dot second">✳</span>
                <b>Paneer roll</b>
                <small>18 plates</small>
                <strong>₹2,160</strong>
              </div>
            </div>
          </div>
          <div className="floating-tag">
            <span>✓</span>
            <div>
              <b>Order saved</b>
              <small>Just now</small>
            </div>
          </div>
          <div className="floating-seal">
            <span>✳</span>
            <small>
              YOUR DAY,
              <br />
              IN GOOD ORDER
            </small>
          </div>
          <div className="art-caption">A clearer picture, at a glance.</div>
        </div>
      </section>
      <section className="features">
        <div>
          <span>01</span>
          <b>Menu that stays up to date</b>
          <p>Keep every item and price in one handy place.</p>
        </div>
        <div>
          <span>02</span>
          <b>Orders, without the scraps</b>
          <p>Build an order and save it in a few taps.</p>
        </div>
        <div>
          <span>03</span>
          <b>A day you can actually measure</b>
          <p>See what sold and what you earned today.</p>
        </div>
      </section>
      <footer className="landing-footer">
        <span>✳ BikriBook</span>
        <span>Small business. Big heart.</span>
        <button onClick={() => go("/register")}>Let’s get started →</button>
      </footer>
    </div>
  );
}
export default App;
