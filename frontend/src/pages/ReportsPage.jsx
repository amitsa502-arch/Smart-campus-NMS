import { useEffect, useState } from "react";
import { Download, FileSpreadsheet } from "lucide-react";
import { dashboardApi, deviceApi } from "../api/nmsApi";

export default function ReportsPage() {
  const [overview, setOverview] = useState(null);
  const [devices, setDevices] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);

  useEffect(() => {
    Promise.all([
      dashboardApi.overview(),
      deviceApi.list({ size: 100 }),
      dashboardApi.auditLogs({ size: 50 }).catch(() => ({ content: [] })),
    ]).then(([ov, devPage, auditPage]) => {
      setOverview(ov);
      setDevices(devPage.content || []);
      setAuditLogs(auditPage.content || []);
    });
  }, []);

  const downloadFile = (filename, content, mimeType) => {
    const blob = new Blob([content], { type: mimeType });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const exportInventoryCsv = () => {
    const header = [
      "DeviceCode",
      "DeviceName",
      "IPAddress",
      "Type",
      "Vendor",
      "Location",
      "Protocol",
      "Status",
      "SimulationMode",
      "CPU%",
      "Memory%",
      "Bandwidth%",
    ].join(",");
    const rows = devices.map((d) =>
      [
        d.deviceCode,
        `"${d.deviceName}"`,
        d.ipAddress,
        d.deviceType,
        `"${d.vendor}"`,
        `"${d.location}"`,
        d.managementProtocol,
        d.status,
        d.simulationMode,
        d.cpuUsage,
        d.memoryUsage,
        d.bandwidthUsage,
      ].join(",")
    );
    downloadFile("campus-network-inventory-report.csv", [header, ...rows].join("\n"), "text/csv");
  };

  const exportSummaryJson = () => {
    downloadFile(
      "campus-nms-executive-report.json",
      JSON.stringify({ generatedAt: new Date().toISOString(), overview, devices }, null, 2),
      "application/json"
    );
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Network Reports</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Export campus inventory, availability SLA, and administrative audit reports.
          </p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={exportInventoryCsv}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-semibold bg-sky-600 hover:bg-sky-500 text-white"
          >
            <Download className="w-4 h-4" />
            Export Inventory CSV
          </button>
          <button
            type="button"
            onClick={exportSummaryJson}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-medium border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900"
          >
            <FileSpreadsheet className="w-4 h-4" />
            Export JSON Report
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <SummaryTile label="Campus Availability" value={`${overview?.deviceAvailabilityPct ?? 0}%`} />
        <SummaryTile label="Monitored Devices" value={devices.length} />
        <SummaryTile label="Audit Trail Entries" value={auditLogs.length} />
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5">
        <h2 className="text-base font-semibold mb-3">Recent Administrative Audit Log</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
              <tr>
                <th className="py-2 pr-4">Timestamp</th>
                <th className="py-2 pr-4">Actor</th>
                <th className="py-2 pr-4">Action</th>
                <th className="py-2 pr-4">Resource</th>
                <th className="py-2 pr-4">Outcome</th>
                <th className="py-2">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {auditLogs.map((log) => (
                <tr key={log.id}>
                  <td className="py-2 pr-4 text-xs text-slate-400 whitespace-nowrap">
                    {new Date(log.createdAt).toLocaleString()}
                  </td>
                  <td className="py-2 pr-4 text-xs font-semibold">{log.actorUsername}</td>
                  <td className="py-2 pr-4 text-xs font-mono">{log.action}</td>
                  <td className="py-2 pr-4 text-xs">
                    {log.targetResource} #{log.targetId || "—"}
                  </td>
                  <td className="py-2 pr-4 text-xs text-emerald-500">{log.outcome}</td>
                  <td className="py-2 text-xs text-slate-500 dark:text-slate-300">{log.details}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

function SummaryTile({ label, value }) {
  return (
    <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5">
      <div className="text-xs uppercase text-slate-500 dark:text-slate-400">{label}</div>
      <div className="text-2xl font-bold mt-1">{value}</div>
    </div>
  );
}
