import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  Activity,
  AlertTriangle,
  Cpu,
  HardDrive,
  Network,
  RefreshCw,
  Server,
  Wifi,
  WifiOff,
} from "lucide-react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { dashboardApi, deviceApi } from "../api/nmsApi";
import { KpiCard } from "../components/KpiCard";
import { StatusBadge } from "../components/StatusBadge";

export default function DashboardPage() {
  const [overview, setOverview] = useState(null);
  const [devices, setDevices] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadDashboard = async () => {
    setLoading(true);
    setError("");
    try {
      const [ov, devPage] = await Promise.all([
        dashboardApi.overview(),
        deviceApi.list({ size: 20 }),
      ]);
      setOverview(ov);
      setDevices(devPage.content || []);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load dashboard data");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  const chartData = devices.slice(0, 8).map((d) => ({
    name: d.deviceCode,
    cpu: d.cpuUsage,
    memory: d.memoryUsage,
    bandwidth: d.bandwidthUsage,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Campus Network Overview</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Real-time health, utilization, active alarms, and recent events across campus devices.
          </p>
        </div>
        <button
          type="button"
          onClick={loadDashboard}
          disabled={loading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-medium border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 hover:bg-slate-50 dark:hover:bg-slate-800"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/15 border border-rose-500/30 text-rose-500 text-sm">
          {error}
        </div>
      )}

      {/* Primary KPI Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <KpiCard
          title="Total Devices"
          value={overview?.totalDevices ?? 0}
          subtitle={`Availability: ${overview?.deviceAvailabilityPct ?? 0}%`}
          icon={Server}
          accent="sky"
        />
        <KpiCard
          title="Online / Offline"
          value={`${overview?.onlineDevices ?? 0} / ${overview?.offlineDevices ?? 0}`}
          subtitle={`Degraded: ${overview?.degradedDevices ?? 0}`}
          icon={(overview?.offlineDevices ?? 0) > 0 ? WifiOff : Wifi}
          accent={(overview?.offlineDevices ?? 0) > 0 ? "amber" : "emerald"}
        />
        <KpiCard
          title="Active Alarms"
          value={overview?.activeAlarms ?? 0}
          subtitle={`Critical alarms: ${overview?.criticalAlarms ?? 0}`}
          icon={AlertTriangle}
          accent={(overview?.criticalAlarms ?? 0) > 0 ? "rose" : "amber"}
        />
        <KpiCard
          title="Avg CPU / Memory"
          value={`${overview?.averageCpuUsage ?? 0}% / ${overview?.averageMemoryUsage ?? 0}%`}
          subtitle={`Avg Bandwidth: ${overview?.averageBandwidthUsage ?? 0}%`}
          icon={Cpu}
          accent="violet"
        />
      </div>

      {/* Charts + Recent Events */}
      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        <div className="xl:col-span-2 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h2 className="text-base font-semibold">Device Resource Utilization (%)</h2>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                CPU, memory, and bandwidth usage by device
              </p>
            </div>
            <Activity className="w-5 h-5 text-sky-500" />
          </div>
          <div className="h-72">
            {chartData.length > 0 ? (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.25} />
                  <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Bar dataKey="cpu" name="CPU %" fill="#0ea5e9" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="memory" name="Memory %" fill="#8b5cf6" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="bandwidth" name="Bandwidth %" fill="#10b981" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            ) : (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">
                No device telemetry available yet.
              </div>
            )}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm flex flex-col">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-base font-semibold">Recent Network Events</h2>
            <Network className="w-5 h-5 text-emerald-500" />
          </div>
          <div className="space-y-3 flex-1 overflow-y-auto max-h-72 pr-1">
            {(overview?.recentEvents || []).length === 0 ? (
              <p className="text-sm text-slate-500">No events recorded yet.</p>
            ) : (
              overview.recentEvents.map((ev) => (
                <div
                  key={ev.id}
                  className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950/60"
                >
                  <div className="flex items-center justify-between gap-2 mb-1">
                    <span className="text-xs font-semibold truncate">{ev.deviceName}</span>
                    <StatusBadge value={ev.dataSource} />
                  </div>
                  <p className="text-xs text-slate-600 dark:text-slate-300">{ev.message}</p>
                  <p className="text-[11px] text-slate-400 mt-1">
                    {ev.eventType} · {new Date(ev.occurredAt).toLocaleString()}
                  </p>
                </div>
              ))
            )}
          </div>
        </div>
      </div>

      {/* Quick Inventory Table */}
      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2">
            <HardDrive className="w-4 h-4 text-sky-500" />
            <h2 className="text-base font-semibold">Managed Campus Devices</h2>
          </div>
          <Link to="/devices" className="text-xs font-semibold text-sky-500 hover:underline">
            Manage all devices →
          </Link>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
              <tr>
                <th className="py-2.5 pr-4">Device</th>
                <th className="py-2.5 pr-4">IP Address</th>
                <th className="py-2.5 pr-4">Type / Vendor</th>
                <th className="py-2.5 pr-4">Protocol</th>
                <th className="py-2.5 pr-4">Status</th>
                <th className="py-2.5 pr-4">Mode</th>
                <th className="py-2.5 text-right">CPU / Mem</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {devices.map((d) => (
                <tr key={d.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                  <td className="py-3 pr-4 font-medium">
                    <Link to={`/devices/${d.id}`} className="text-sky-500 hover:underline">
                      {d.deviceName}
                    </Link>
                    <div className="text-xs text-slate-400">{d.deviceCode}</div>
                  </td>
                  <td className="py-3 pr-4 font-mono text-xs">{d.ipAddress}</td>
                  <td className="py-3 pr-4">
                    {d.deviceType} · {d.vendor}
                  </td>
                  <td className="py-3 pr-4">{d.managementProtocol}</td>
                  <td className="py-3 pr-4">
                    <StatusBadge value={d.status} />
                  </td>
                  <td className="py-3 pr-4">
                    <StatusBadge value={d.simulationMode ? "SIMULATED" : "LIVE"} />
                  </td>
                  <td className="py-3 text-right font-mono text-xs">
                    {d.cpuUsage}% / {d.memoryUsage}%
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
