import { useEffect, useState } from "react";
import { Shield, SunMoon, UserPlus } from "lucide-react";
import { authApi } from "../api/nmsApi";
import { useAuth } from "../context/AuthContext";
import { useTheme } from "../context/ThemeContext";

export default function SettingsPage() {
  const { user } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [users, setUsers] = useState([]);
  const [form, setForm] = useState({
    username: "",
    email: "",
    password: "",
    fullName: "",
    role: "ROLE_OPERATOR",
  });
  const [feedback, setFeedback] = useState("");

  const isAdmin = user?.role === "ROLE_ADMIN";

  useEffect(() => {
    if (isAdmin) {
      authApi.listUsers().then(setUsers).catch(() => {});
    }
  }, [isAdmin]);

  const handleCreateUser = async (e) => {
    e.preventDefault();
    setFeedback("");
    try {
      await authApi.createUser(form);
      setForm({ username: "", email: "", password: "", fullName: "", role: "ROLE_OPERATOR" });
      setFeedback("User created successfully.");
      const updated = await authApi.listUsers();
      setUsers(updated);
    } catch (err) {
      setFeedback(err.response?.data?.message || "Failed to create user");
    }
  };

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Settings & Administration</h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Appearance preferences, operator account profile, and role-based user access.
        </p>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <SunMoon className="w-5 h-5 text-sky-500" />
          <div>
            <div className="font-semibold text-sm">Dashboard Theme</div>
            <div className="text-xs text-slate-500 dark:text-slate-400">
              Current theme: {theme === "dark" ? "Dark Mode" : "Light Mode"}
            </div>
          </div>
        </div>
        <button
          type="button"
          onClick={toggleTheme}
          className="px-4 py-2 rounded-xl text-sm font-medium border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800"
        >
          Switch to {theme === "dark" ? "Light" : "Dark"}
        </button>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 space-y-2">
        <div className="flex items-center gap-2 mb-2">
          <Shield className="w-4 h-4 text-emerald-500" />
          <h2 className="text-base font-semibold">Current Session Profile</h2>
        </div>
        <div className="text-sm">Name: {user?.fullName}</div>
        <div className="text-sm text-slate-500 dark:text-slate-400">
          Username: {user?.username} · Email: {user?.email} · Role: {user?.role}
        </div>
      </div>

      {isAdmin && (
        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 space-y-4">
          <div className="flex items-center gap-2">
            <UserPlus className="w-4 h-4 text-sky-500" />
            <h2 className="text-base font-semibold">RBAC User Management (Admin Only)</h2>
          </div>

          {feedback && (
            <div className="p-3 rounded-xl bg-sky-500/15 text-sky-400 text-xs">{feedback}</div>
          )}

          <form onSubmit={handleCreateUser} className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input
              required
              placeholder="Username"
              value={form.username}
              onChange={(e) => setForm({ ...form, username: e.target.value })}
              className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
            />
            <input
              required
              type="email"
              placeholder="Email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
            />
            <input
              required
              placeholder="Full Name"
              value={form.fullName}
              onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
            />
            <input
              required
              type="password"
              minLength={8}
              placeholder="Password (min 8 chars)"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
            />
            <select
              value={form.role}
              onChange={(e) => setForm({ ...form, role: e.target.value })}
              className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
            >
              <option value="ROLE_ADMIN">ROLE_ADMIN</option>
              <option value="ROLE_OPERATOR">ROLE_OPERATOR</option>
              <option value="ROLE_VIEWER">ROLE_VIEWER</option>
            </select>
            <button
              type="submit"
              className="px-4 py-2 rounded-xl text-sm font-semibold bg-sky-600 hover:bg-sky-500 text-white"
            >
              Create Account
            </button>
          </form>

          <div className="divide-y divide-slate-200 dark:divide-slate-800 pt-2">
            {users.map((u) => (
              <div key={u.id} className="py-2 flex items-center justify-between text-xs">
                <div>
                  <span className="font-semibold">{u.username}</span> ({u.fullName}) — {u.email}
                </div>
                <span className="px-2 py-0.5 rounded bg-slate-200 dark:bg-slate-800">{u.role}</span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
