import { useEffect, useState } from "react";
import { Archive, BellRing, CheckCircle2, RefreshCw, ShieldCheck, UserCheck } from "lucide-react";
import { alarmApi, deviceApi } from "../api/nmsApi";
import { StatusBadge } from "../components/StatusBadge";

export default function AlarmsPage() {
  const [alarms, setAlarms] = useState([]);
  const [devices, setDevices] = useState([]);
  const [severity, setSeverity] = useState("");
  const [status, setStatus] = useState("");
  const [deviceId, setDeviceId] = useState("");
  const [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState("");

  const loadData = async () => {
    setLoading(true);
    setNotice("");
    try {
      const devPage = await deviceApi.list({ size: 100 });
      setDevices(devPage.content || []);

      const params = { size: 50 };
      if (severity) params.severity = severity;
      if (status) params.status = status;
      if (deviceId) params.deviceId = deviceId;
      const alarmPage = await alarmApi.list(params);
      setAlarms(alarmPage.content || []);
    } catch (err) {
      if (err.response?.status === 404) {
        setAlarms([]);
        setNotice("Alarm lifecycle API endpoints will activate in Phase 8.");
      } else {
        setNotice(err.response?.data?.message || "Unable to load alarms");
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [severity, status, deviceId]);

  const runAction = async (actionFn) => {
    try {
      await actionFn();
      await loadData();
    } catch (err) {
      setNotice(err.response?.data?.message || "Alarm action failed");
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Alarm Lifecycle Management</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Detection, acknowledgement, assignment, resolution, and closure with deduplication.
          </p>
        </div>
        <button
          type="button"
          onClick={loadData}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-medium border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      {/* Filters */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-4">
        <select
          value={severity}
          onChange={(e) => setSeverity(e.target.value)}
          className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
        >
          <option value="">All Severities</option>
          <option value="CRITICAL">Critical</option>
          <option value="MAJOR">Major</option>
          <option value="MINOR">Minor</option>
          <option value="WARNING">Warning</option>
          <option value="CLEARED">Cleared</option>
        </select>
        <select
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
        >
          <option value="">All Lifecycle States</option>
          <option value="DETECTED">Detected</option>
          <option value="ACTIVE">Active</option>
          <option value="ACKNOWLEDGED">Acknowledged</option>
          <option value="ASSIGNED">Assigned</option>
          <option value="RESOLVED">Resolved</option>
          <option value="CLOSED">Closed</option>
          <option value="CLEARED">Cleared</option>
        </select>
        <select
          value={deviceId}
          onChange={(e) => setDeviceId(e.target.value)}
          className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
        >
          <option value="">All Devices</option>
          {devices.map((d) => (
            <option key={d.id} value={d.id}>
              {d.deviceName} ({d.ipAddress})
            </option>
          ))}
        </select>
      </div>

      {notice && (
        <div className="p-4 rounded-xl bg-sky-500/10 border border-sky-500/30 text-sky-400 text-sm">
          {notice}
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950/60">
              <tr>
                <th className="px-4 py-3">Alarm ID</th>
                <th className="px-4 py-3">Device</th>
                <th className="px-4 py-3">Description</th>
                <th className="px-4 py-3">Severity</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3">Ack / Assignee</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {alarms.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-10 text-center text-slate-500">
                    <BellRing className="w-6 h-6 mx-auto mb-2 opacity-40" />
                    No alarms match the current filters.
                  </td>
                </tr>
              ) : (
                alarms.map((a) => (
                  <tr key={a.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                    <td className="px-4 py-3 font-mono text-xs">{a.alarmCode}</td>
                    <td className="px-4 py-3 font-medium">{a.deviceName}</td>
                    <td className="px-4 py-3 text-xs">
                      <div className="font-semibold">{a.title}</div>
                      <div className="text-slate-500 dark:text-slate-400">{a.description}</div>
                      {a.resolutionDetails && (
                        <div className="text-emerald-500 mt-0.5">
                          Resolution: {a.resolutionDetails}
                          {(a.lifecycleStatus === "RESOLVED" || a.lifecycleStatus === "CLEARED") && (
                          <button
                            type="button"
                            title="Close Alarm"
                            onClick={() => runAction(() => alarmApi.close(a.id))}
                            className="p-1.5 rounded-lg bg-slate-500/15 text-slate-400 hover:bg-slate-500/25"
                          >
                            <Archive className="w-4 h-4" />
                          </button>
                        )}
                      </div>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge value={a.severity} />
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge value={a.lifecycleStatus} />
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-400">
                      {new Date(a.createdAt).toLocaleString()}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <div>Ack: {a.acknowledgedBy || "—"}</div>
                      <div>Assigned: {a.assignedTo || "—"}</div>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        {a.lifecycleStatus === "ACTIVE" && (
                          <button
                            type="button"
                            title="Acknowledge"
                            onClick={() => runAction(() => alarmApi.acknowledge(a.id))}
                            className="p-1.5 rounded-lg bg-sky-500/15 text-sky-400 hover:bg-sky-500/25"
                          >
                            <ShieldCheck className="w-4 h-4" />
                          </button>
                        )}
                        {(a.lifecycleStatus === "ACTIVE" || a.lifecycleStatus === "ACKNOWLEDGED") && (
                          <button
                            type="button"
                            title="Assign"
                            onClick={() => {
                              const assignee = window.prompt("Assign alarm to username:", "operator");
                              if (assignee) runAction(() => alarmApi.assign(a.id, assignee));
                            }}
                            className="p-1.5 rounded-lg bg-indigo-500/15 text-indigo-400 hover:bg-indigo-500/25"
                          >
                            <UserCheck className="w-4 h-4" />
                          </button>
                        )}
                        {a.lifecycleStatus !== "RESOLVED" && a.lifecycleStatus !== "CLOSED" && (
                          <button
                            type="button"
                            title="Resolve"
                            onClick={() => {
                              const details = window.prompt("Resolution details:", "Verified interface recovery");
                              if (details) runAction(() => alarmApi.resolve(a.id, details));
                            }}
                            className="p-1.5 rounded-lg bg-emerald-500/15 text-emerald-400 hover:bg-emerald-500/25"
                          >
                            <CheckCircle2 className="w-4 h-4" />
                          </button>
                        )}
                        {(a.lifecycleStatus === "RESOLVED" || a.lifecycleStatus === "CLEARED") && (
                          <button
                            type="button"
                            title="Close Alarm"
                            onClick={() => runAction(() => alarmApi.close(a.id))}
                            className="p-1.5 rounded-lg bg-slate-500/15 text-slate-400 hover:bg-slate-500/25"
                          >
                            <Archive className="w-4 h-4" />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
