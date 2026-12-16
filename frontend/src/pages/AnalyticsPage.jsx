import { useEffect, useState } from "react";
import { BarChart3 } from "lucide-react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { deviceApi } from "../api/nmsApi";

const COLORS = ["#0ea5e9", "#8b5cf6", "#10b981", "#f59e0b"];

export default function AnalyticsPage() {
  const [summary, setSummary] = useState(null);
  const [devices, setDevices] = useState([]);

  useEffect(() => {
    Promise.all([deviceApi.summary(), deviceApi.list({ size: 50 })]).then(([sum, devPage]) => {
      setSummary(sum);
      setDevices(devPage.content || []);
    });
  }, []);

  const typeData = summary
    ? Object.entries(summary.byType || {}).map(([name, value]) => ({ name, value }))
    : [];

  const protocolData = summary
    ? Object.entries(summary.byProtocol || {}).map(([name, value]) => ({ name, value }))
    : [];

  const perfData = devices.map((d) => ({
    device: d.deviceCode,
    cpu: d.cpuUsage,
    memory: d.memoryUsage,
    bandwidth: d.bandwidthUsage,
  }));

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Performance Analytics</h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Cross-campus CPU, memory, bandwidth, device type, and protocol distribution.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5">
          <div className="flex items-center gap-2 mb-4">
            <BarChart3 className="w-4 h-4 text-sky-500" />
            <h2 className="text-base font-semibold">Inventory by Device Type</h2>
          </div>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie data={typeData} dataKey="value" nameKey="name" outerRadius={90} label>
                  {typeData.map((entry, idx) => (
                    <Cell key={entry.name} fill={COLORS[idx % COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5">
          <h2 className="text-base font-semibold mb-4">Inventory by Management Protocol</h2>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={protocolData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.25} />
                <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                <Tooltip />
                <Bar dataKey="value" name="Devices" fill="#0ea5e9" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5">
        <h2 className="text-base font-semibold mb-4">Per-Device Resource Comparison</h2>
        <div className="h-80">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={perfData}>
              <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.25} />
              <XAxis dataKey="device" tick={{ fontSize: 11 }} />
              <YAxis domain={[0, 100]} tick={{ fontSize: 11 }} />
              <Tooltip />
              <Bar dataKey="cpu" name="CPU %" fill="#0ea5e9" />
              <Bar dataKey="memory" name="Memory %" fill="#8b5cf6" />
              <Bar dataKey="bandwidth" name="Bandwidth %" fill="#10b981" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
