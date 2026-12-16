import { useEffect, useState } from "react";
import { Network, Play, Terminal } from "lucide-react";
import { deviceApi, protocolApi } from "../api/nmsApi";
import { StatusBadge } from "../components/StatusBadge";

const TABS = ["SNMP", "NETCONF", "RESTCONF", "OPENNMS"];

export default function ProtocolsPage() {
  const [activeTab, setActiveTab] = useState("SNMP");
  const [devices, setDevices] = useState([]);
  const [selectedDeviceId, setSelectedDeviceId] = useState("");
  const [netconfOp, setNetconfOp] = useState("GET_CONFIG");
  const [restconfMethod, setRestconfMethod] = useState("GET");
  const [restconfPath, setRestconfPath] = useState("/restconf/data/ietf-interfaces:interfaces");
  const [restconfPayload, setRestconfPayload] = useState('{"ietf-interfaces:interface":[{"name":"GigabitEthernet0/1","description":"Updated via SC-NMS"}]}');
  const [output, setOutput] = useState(null);
  const [running, setRunning] = useState(false);

  useEffect(() => {
    deviceApi.list({ size: 50 }).then((data) => {
      const list = data.content || [];
      setDevices(list);
      if (list.length > 0) setSelectedDeviceId(String(list[0].id));
    });
  }, []);

  const filteredDevices = devices.filter(
    (d) =>
      activeTab === "OPENNMS" ||
      d.managementProtocol === activeTab ||
      d.managementProtocol === "MULTI"
  );

  const executeProtocolAction = async () => {
    if (!selectedDeviceId) return;
    setRunning(true);
    setOutput(null);
    try {
      let res;
      if (activeTab === "SNMP") {
        res = await protocolApi.pollSnmp(selectedDeviceId);
      } else if (activeTab === "NETCONF") {
        if (netconfOp === "GET") {
          res = await protocolApi.netconfGet(selectedDeviceId, "");
        } else if (netconfOp === "TEST") {
          res = await protocolApi.netconfTest(selectedDeviceId);
        } else {
          res = await protocolApi.netconfGetConfig(selectedDeviceId, "");
        }
      } else if (activeTab === "RESTCONF") {
        if (restconfMethod === "GET") {
          res = await protocolApi.restconfQuery(selectedDeviceId, restconfPath);
        } else {
          res = await protocolApi.restconfModify(
            selectedDeviceId,
            restconfMethod,
            restconfPath,
            restconfPayload
          );
        }
      } else {
        res = await protocolApi.openNmsStatus();
      }
      setOutput({ ok: true, data: res });
    } catch (err) {
      setOutput({
        ok: false,
        data: err.response?.data || {
          message:
            err.response?.status === 404
              ? `${activeTab} live protocol adapter will be enabled in Phases 5-7.`
              : err.message,
        },
      });
    } finally {
      setRunning(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Protocol Management</h1>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Operate SNMPv2c/v3 (SNMP4J), NETCONF (Apache MINA SSHD), RESTCONF (RFC 8040), and OpenNMS integrations.
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {TABS.map((tab) => (
          <button
            key={tab}
            type="button"
            onClick={() => {
              setActiveTab(tab);
              setOutput(null);
            }}
            className={`px-4 py-2 rounded-xl text-sm font-semibold transition-colors ${
              activeTab === tab
                ? "bg-sky-600 text-white"
                : "border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 text-slate-600 dark:text-slate-300"
            }`}
          >
            {tab}
          </button>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 space-y-4">
          <div className="flex items-center gap-2">
            <Network className="w-4 h-4 text-sky-500" />
            <h2 className="text-base font-semibold">{activeTab} Enabled Devices</h2>
          </div>

          <div className="space-y-2 max-h-72 overflow-y-auto">
            {filteredDevices.length === 0 ? (
              <p className="text-sm text-slate-500">No devices configured for {activeTab}.</p>
            ) : (
              filteredDevices.map((d) => (
                <div
                  key={d.id}
                  onClick={() => setSelectedDeviceId(String(d.id))}
                  className={`p-3 rounded-xl border cursor-pointer transition-colors ${
                    String(d.id) === selectedDeviceId
                      ? "border-sky-500 bg-sky-500/10"
                      : "border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950/60"
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-sm">{d.deviceName}</span>
                    <StatusBadge value={d.simulationMode ? "SIMULATED" : "LIVE"} />
                  </div>
                  <div className="text-xs text-slate-500 dark:text-slate-400 font-mono mt-1">
                    {d.ipAddress} · {d.vendor} · Protocol: {d.managementProtocol}
                  </div>
                </div>
              ))
            )}
          </div>

          {activeTab === "NETCONF" && (
            <label className="block space-y-1">
              <span className="text-xs font-medium text-slate-500">NETCONF Operation</span>
              <select
                value={netconfOp}
                onChange={(e) => setNetconfOp(e.target.value)}
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
              >
                <option value="GET_CONFIG">&lt;get-config&gt; (Running Configuration)</option>
                <option value="GET">&lt;get&gt; (Operational State)</option>
                <option value="TEST">Test SSH Session &amp; Capabilities</option>
              </select>
            </label>
          )}

          {activeTab === "RESTCONF" && (
            <div className="space-y-3">
              <div className="grid grid-cols-3 gap-2">
                <label className="block space-y-1">
                  <span className="text-xs font-medium text-slate-500">HTTP Method</span>
                  <select
                    value={restconfMethod}
                    onChange={(e) => setRestconfMethod(e.target.value)}
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
                  >
                    <option value="GET">GET (Read)</option>
                    <option value="PATCH">PATCH (Admin Config)</option>
                    <option value="PUT">PUT (Admin Replace)</option>
                  </select>
                </label>
                <label className="block space-y-1 col-span-2">
                  <span className="text-xs font-medium text-slate-500">YANG Resource Path</span>
                  <input
                    type="text"
                    value={restconfPath}
                    onChange={(e) => setRestconfPath(e.target.value)}
                    className="w-full px-3 py-2 text-xs font-mono rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
                  />
                </label>
              </div>
              {restconfMethod !== "GET" && (
                <label className="block space-y-1">
                  <span className="text-xs font-medium text-slate-500">YANG JSON Payload</span>
                  <textarea
                    rows={3}
                    value={restconfPayload}
                    onChange={(e) => setRestconfPayload(e.target.value)}
                    className="w-full px-3 py-2 text-xs font-mono rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
                  />
                </label>
              )}
            </div>
          )}

          <button
            type="button"
            disabled={running || (activeTab !== "OPENNMS" && !selectedDeviceId)}
            onClick={executeProtocolAction}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-semibold bg-sky-600 hover:bg-sky-500 text-white disabled:opacity-60"
          >
            <Play className="w-4 h-4" />
            {running ? "Executing..." : `Run ${activeTab} Operation`}
          </button>
        </div>

        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-5 flex flex-col">
          <div className="flex items-center gap-2 mb-3">
            <Terminal className="w-4 h-4 text-emerald-500" />
            <h2 className="text-base font-semibold">Protocol Response Console</h2>
          </div>
          <pre className="flex-1 p-4 rounded-xl bg-slate-950 text-slate-200 text-xs font-mono overflow-auto min-h-[260px]">
            {output
              ? JSON.stringify(output, null, 2)
              : `Select a device and click "Run ${activeTab} Operation" to inspect live or simulated protocol output.`}
          </pre>
        </div>
      </div>
    </div>
  );
}
