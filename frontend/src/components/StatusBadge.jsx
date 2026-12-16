export function StatusBadge({ value, variant = "status" }) {
  const styles = {
    ONLINE: "bg-emerald-500/15 text-emerald-500 border-emerald-500/30",
    OFFLINE: "bg-rose-500/15 text-rose-500 border-rose-500/30",
    DEGRADED: "bg-amber-500/15 text-amber-500 border-amber-500/30",
    UNKNOWN: "bg-slate-500/15 text-slate-400 border-slate-500/30",
    CRITICAL: "bg-rose-500/20 text-rose-400 border-rose-500/40",
    MAJOR: "bg-orange-500/20 text-orange-400 border-orange-500/40",
    MINOR: "bg-amber-500/20 text-amber-400 border-amber-500/40",
    WARNING: "bg-yellow-500/20 text-yellow-400 border-yellow-500/40",
    CLEARED: "bg-emerald-500/15 text-emerald-400 border-emerald-500/30",
    ACTIVE: "bg-rose-500/15 text-rose-400 border-rose-500/30",
    ACKNOWLEDGED: "bg-sky-500/15 text-sky-400 border-sky-500/30",
    ASSIGNED: "bg-indigo-500/15 text-indigo-400 border-indigo-500/30",
    RESOLVED: "bg-emerald-500/15 text-emerald-400 border-emerald-500/30",
    CLOSED: "bg-slate-500/15 text-slate-400 border-slate-500/30",
    SIMULATED: "bg-violet-500/15 text-violet-400 border-violet-500/30",
    LIVE: "bg-emerald-500/15 text-emerald-400 border-emerald-500/30",
    SYSTEM: "bg-sky-500/15 text-sky-400 border-sky-500/30",
    INFO: "bg-sky-500/15 text-sky-400 border-sky-500/30",
  };

  const key = String(value || "UNKNOWN").toUpperCase();
  const cls = styles[key] || "bg-slate-500/15 text-slate-400 border-slate-500/30";

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium border ${cls}`}
      data-variant={variant}
    >
      {key}
    </span>
  );
}
