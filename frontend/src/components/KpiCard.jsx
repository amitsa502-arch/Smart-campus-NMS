export function KpiCard({ title, value, subtitle, icon: Icon, accent = "sky" }) {
  const accents = {
    sky: "bg-sky-500/15 text-sky-500 dark:text-sky-400",
    emerald: "bg-emerald-500/15 text-emerald-500 dark:text-emerald-400",
    rose: "bg-rose-500/15 text-rose-500 dark:text-rose-400",
    amber: "bg-amber-500/15 text-amber-500 dark:text-amber-400",
    violet: "bg-violet-500/15 text-violet-500 dark:text-violet-400",
  };

  return (
    <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500 dark:text-slate-400">
            {title}
          </p>
          <p className="mt-2 text-2xl font-bold text-slate-900 dark:text-slate-100">{value}</p>
          {subtitle && (
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{subtitle}</p>
          )}
        </div>
        {Icon && (
          <div className={`p-2.5 rounded-xl ${accents[accent] || accents.sky}`}>
            <Icon className="w-5 h-5" />
          </div>
        )}
      </div>
    </div>
  );
}
