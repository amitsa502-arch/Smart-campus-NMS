import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Activity, RefreshCw } from "lucide-react";
import { dashboardApi, deviceApi } from "../api/nmsApi";
import { StatusBadge } from "../components/StatusBadge";

export default function MonitoringPage() {
  const [devices, setDevices] = useState([]);
  const [events, setEvents] = useState([]);
  const [autoRefreshSec, setAutoRefreshSec] = useState(0);
  const [loading, setLoading] = useState(true);

  const loadData = async () => {
    setLoading(true);
    try {
      const [devPage, evPage] = await Promise.all([
        deviceApi.list({ size: 50 }),
        dashboardApi.events({ size: 25 }),
      ]);
      setDevices(devPage.content || []);
      setEvents(evPage.content || []);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  useEffect(() => {
    if (!autoRefreshSec) return undefined;
    const timer = setInterval(loadData, autoRefreshSec * 1000);
    return () => clearInterval(timer);
  }, [autoRefreshSec]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Network Monitoring</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Live reachability, resource utilization, and campus device event stream.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <select
            value={autoRefreshSec}
            onChange={(e) => setAutoRefreshSec(Number(e.target.value))}
            className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900"
          >
            <option value={0}>Auto-refresh: Off</option>
            <option value={10}>Every 10s</option>
            <option value={30}>Every 30s</option>
          </select>
          <button
            type="button"
            onClick={loadData}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-medium border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? "animate-spin" : ""}`} />
            Refresh
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4">
        {devices.map((d) => (
          <Link
            key={d.id}
            to={`/devices/${d.id}`}
            className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-4 hover:border-sky-500/50 transition-colors"
          >
            <div className="flex items-center justify-between gap-2 mb-2">
              <span className="font-semibold text-sm truncate">{d.deviceName}</span>
              <StatusBadge value={d.status} />
            </div>
            <div className="text-xs text-slate-500 dark:text-slate-400 font-mono mb-3">
              {d.ipAddress} · {d.managementProtocol}
            </div>
            <div className="space-y-1.5 text-xs">
              <ProgressBar label="CPU" value={d.cpuUsage} />
              <ProgressBar label="Memory" value={d.memoryUsage} />
              <ProgressBar label="Bandwidth" value={d.bandwidthUsage} />
            </div>
            <div className="mt-3 flex items-center justify-between text-[11px] text-slate-400">
              <StatusBadge value={d.simulationMode ? "SIMULATED" : "LIVE"} />
              <span>{d.lastPolledAt ? new Date(d.lastPolledAt).toLocaleTimeString() : "Not polled"}</span>
            </div>
          </Link>
        ))}
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm">
        <div className="flex items-center gap-2 mb-4">
          <Activity className="w-4 h-4 text-sky-500" />
          <h2 className="text-base font-semibold">Network Event Log</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
              <tr>
                <th className="py-2 pr-4">Time</th>
                <th className="py-2 pr-4">Device</th>
                <th className="py-2 pr-4">Event</th>
                <th className="py-2 pr-4">Protocol</th>
                <th className="py-2 pr-4">Source</th>
                <th className="py-2">Message</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {events.map((ev) => (
                <tr key={ev.id}>
                  <td className="py-2.5 pr-4 text-xs text-slate-400 whitespace-nowrap">
                    {new Date(ev.occurredAt).toLocaleString()}
                  </td>
                  <td className="py-2.5 pr-4 font-medium text-xs">{ev.deviceName}</td>
                  <td className="py-2.5 pr-4 text-xs">{ev.eventType}</td>
                  <td className="py-2.5 pr-4 text-xs">{ev.protocol || "—"}</td>
                  <td className="py-2.5 pr-4">
                    <StatusBadge value={ev.dataSource} />
                  </td>
                  <td className="py-2.5 text-xs text-slate-600 dark:text-slate-300">{ev.message}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

function ProgressBar({ label, value }) {
  const pct = Math.min(100, Math.max(0, Number(value || 0)));
  const color = pct >= 85 ? "bg-rose-500" : pct >= 70 ? "bg-amber-500" : "bg-sky-500";
  return (
    <div>
      <div className="flex justify-between mb-0.5">
        <span className="text-slate-500 dark:text-slate-400">{label}</span>
        <span className="font-mono">{pct}%</span>
      </div>
      <div className="h-1.5 rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
        <div className={`h-full ${color}`} style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}
