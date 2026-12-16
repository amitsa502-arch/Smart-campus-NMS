import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, Cpu, HardDrive, Network, Timer } from "lucide-react";
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { dashboardApi, deviceApi } from "../api/nmsApi";
import { KpiCard } from "../components/KpiCard";
import { StatusBadge } from "../components/StatusBadge";

export default function DeviceDetailsPage() {
  const { id } = useParams();
  const [device, setDevice] = useState(null);
  const [metrics, setMetrics] = useState([]);
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    setLoading(true);
    setError("");
    Promise.all([
      deviceApi.get(id),
      deviceApi.metrics(id, 30),
      dashboardApi.events({ deviceId: id, size: 15 }),
    ])
      .then(([dev, met, evPage]) => {
        setDevice(dev);
        setMetrics([...(met || [])].reverse());
        setEvents(evPage.content || []);
      })
      .catch((err) => setError(err.response?.data?.message || "Failed to load device details"))
      .finally(() => setLoading(false));
  }, [id]);

  if (loading) {
    return <div className="p-6 text-sm text-slate-500">Loading device telemetry...</div>;
  }

  if (error || !device) {
    return (
      <div className="space-y-4">
        <Link to="/devices" className="inline-flex items-center gap-1.5 text-sm text-sky-500">
          <ArrowLeft className="w-4 h-4" /> Back to Devices
        </Link>
        <div className="p-4 rounded-xl bg-rose-500/15 border border-rose-500/30 text-rose-500 text-sm">
          {error || "Device not found"}
        </div>
      </div>
    );
  }

  const chartSeries = metrics.map((m) => ({
    time: new Date(m.recordedAt).toLocaleTimeString(),
    cpu: m.cpuUsage,
    memory: m.memoryUsage,
    bandwidth: m.bandwidthUtilization,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link to="/devices" className="inline-flex items-center gap-1.5 text-xs text-sky-500 mb-2">
            <ArrowLeft className="w-3.5 h-3.5" /> Back to Devices
          </Link>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight">{device.deviceName}</h1>
            <StatusBadge value={device.status} />
            <StatusBadge value={device.simulationMode ? "SIMULATED" : "LIVE"} />
          </div>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            {device.deviceCode} · {device.ipAddress} · {device.vendor} {device.model || ""} ·{" "}
            {device.location}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <KpiCard
          title="CPU Usage"
          value={`${device.cpuUsage}%`}
          subtitle={`Threshold: ${device.cpuThreshold}%`}
          icon={Cpu}
          accent="sky"
        />
        <KpiCard
          title="Memory Usage"
          value={`${device.memoryUsage}%`}
          subtitle={`Threshold: ${device.memoryThreshold}%`}
          icon={HardDrive}
          accent="violet"
        />
        <KpiCard
          title="Bandwidth Usage"
          value={`${device.bandwidthUsage}%`}
          subtitle={`Threshold: ${device.bandwidthThreshold}%`}
          icon={Network}
          accent="emerald"
        />
        <KpiCard
          title="Uptime"
          value={`${Math.floor((device.uptimeSeconds || 0) / 3600)}h`}
          subtitle={`Protocol: ${device.managementProtocol}`}
          icon={Timer}
          accent="amber"
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm">
          <h2 className="text-base font-semibold mb-4">Telemetry Trend</h2>
          <div className="h-72">
            {chartSeries.length > 0 ? (
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartSeries}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.25} />
                  <XAxis dataKey="time" tick={{ fontSize: 11 }} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Line type="monotone" dataKey="cpu" name="CPU %" stroke="#0ea5e9" strokeWidth={2} />
                  <Line type="monotone" dataKey="memory" name="Memory %" stroke="#8b5cf6" strokeWidth={2} />
                  <Line type="monotone" dataKey="bandwidth" name="Bandwidth %" stroke="#10b981" strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            ) : (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">
                No metric samples collected for this device yet.
              </div>
            )}
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 shadow-sm space-y-3">
          <h2 className="text-base font-semibold">Protocol Endpoints & Masked Secrets</h2>
          <dl className="text-xs space-y-2.5">
            <Row label="SNMP" value={`${device.snmpVersion} on port ${device.snmpPort} (Community: ${device.snmpCommunityMasked || "not set"})`} />
            <Row label="NETCONF" value={`SSH port ${device.netconfPort} (User: ${device.netconfUsername || "not set"}, Pass: ${device.netconfPasswordMasked || "not set"})`} />
            <Row label="RESTCONF" value={`${device.restconfBaseUrl || `port ${device.restconfPort}`} (Pass: ${device.restconfPasswordMasked || "not set"})`} />
            <Row label="Last Polled" value={device.lastPolledAt ? new Date(device.lastPolledAt).toLocaleString() : "Never"} />
          </dl>

          <div className="pt-3 border-t border-slate-200 dark:border-slate-800">
            <h3 className="text-sm font-semibold mb-2">Recent Device Events</h3>
            <div className="space-y-2 max-h-44 overflow-y-auto">
              {events.length === 0 ? (
                <p className="text-xs text-slate-500">No events for this device.</p>
              ) : (
                events.map((ev) => (
                  <div key={ev.id} className="text-xs p-2 rounded-lg bg-slate-50 dark:bg-slate-950/60">
                    <div className="font-medium">{ev.eventType}</div>
                    <div className="text-slate-500 dark:text-slate-400">{ev.message}</div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function Row({ label, value }) {
  return (
    <div className="flex flex-col gap-0.5 p-2.5 rounded-xl bg-slate-50 dark:bg-slate-950/60">
      <dt className="font-semibold text-slate-500 dark:text-slate-400">{label}</dt>
      <dd className="text-slate-800 dark:text-slate-200 break-all">{value}</dd>
    </div>
  );
}
