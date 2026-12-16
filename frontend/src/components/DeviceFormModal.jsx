import { useEffect, useState } from "react";
import { X } from "lucide-react";

const INITIAL_FORM = {
  deviceCode: "",
  deviceName: "",
  ipAddress: "",
  deviceType: "SWITCH",
  vendor: "Cisco",
  model: "",
  location: "",
  managementProtocol: "SNMP",
  simulationMode: true,
  snmpPort: 161,
  snmpVersion: "v2c",
  snmpCommunity: "",
  snmpV3Username: "",
  snmpV3AuthPass: "",
  snmpV3PrivPass: "",
  netconfPort: 830,
  netconfUsername: "",
  netconfPassword: "",
  restconfPort: 443,
  restconfBaseUrl: "",
  restconfUsername: "",
  restconfPassword: "",
  cpuThreshold: 85,
  memoryThreshold: 85,
  bandwidthThreshold: 80,
};

export default function DeviceFormModal({ open, device, onClose, onSave }) {
  const [form, setForm] = useState(INITIAL_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (device) {
      setForm({
        ...INITIAL_FORM,
        deviceCode: device.deviceCode || "",
        deviceName: device.deviceName || "",
        ipAddress: device.ipAddress || "",
        deviceType: device.deviceType || "SWITCH",
        vendor: device.vendor || "",
        model: device.model || "",
        location: device.location || "",
        managementProtocol: device.managementProtocol || "SNMP",
        simulationMode: Boolean(device.simulationMode),
        snmpPort: device.snmpPort || 161,
        snmpVersion: device.snmpVersion || "v2c",
        snmpV3Username: device.snmpV3Username || "",
        netconfPort: device.netconfPort || 830,
        netconfUsername: device.netconfUsername || "",
        restconfPort: device.restconfPort || 443,
        restconfBaseUrl: device.restconfBaseUrl || "",
        restconfUsername: device.restconfUsername || "",
        cpuThreshold: device.cpuThreshold ?? 85,
        memoryThreshold: device.memoryThreshold ?? 85,
        bandwidthThreshold: device.bandwidthThreshold ?? 80,
      });
    } else {
      setForm(INITIAL_FORM);
    }
    setError("");
  }, [device, open]);

  if (!open) return null;

  const updateField = (key, value) => setForm((prev) => ({ ...prev, [key]: value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError("");
    try {
      const payload = {
        ...form,
        snmpPort: Number(form.snmpPort),
        netconfPort: Number(form.netconfPort),
        restconfPort: Number(form.restconfPort),
        cpuThreshold: Number(form.cpuThreshold),
        memoryThreshold: Number(form.memoryThreshold),
        bandwidthThreshold: Number(form.bandwidthThreshold),
      };
      await onSave(payload);
      onClose();
    } catch (err) {
      const details = err.response?.data?.details?.join("; ");
      setError(details || err.response?.data?.message || "Failed to save device");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 overflow-y-auto">
      <div className="w-full max-w-2xl rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-2xl my-8">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200 dark:border-slate-800">
          <h2 className="text-lg font-semibold">
            {device ? `Edit Device: ${device.deviceName}` : "Add Network Device"}
          </h2>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 max-h-[75vh] overflow-y-auto">
          {error && (
            <div className="p-3 rounded-xl bg-rose-500/15 border border-rose-500/30 text-rose-500 text-sm">
              {error}
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Field label="Device Code *">
              <input
                required
                value={form.deviceCode}
                onChange={(e) => updateField("deviceCode", e.target.value)}
                placeholder="SW-CORE-01"
                className={inputCls}
              />
            </Field>
            <Field label="Device Name *">
              <input
                required
                value={form.deviceName}
                onChange={(e) => updateField("deviceName", e.target.value)}
                placeholder="Science Block Switch"
                className={inputCls}
              />
            </Field>
            <Field label="IP Address *">
              <input
                required
                value={form.ipAddress}
                onChange={(e) => updateField("ipAddress", e.target.value)}
                placeholder="10.10.20.5"
                className={inputCls}
              />
            </Field>
            <Field label="Device Type *">
              <select
                value={form.deviceType}
                onChange={(e) => updateField("deviceType", e.target.value)}
                className={inputCls}
              >
                <option value="ROUTER">Router</option>
                <option value="SWITCH">Switch</option>
                <option value="FIREWALL">Firewall</option>
                <option value="ACCESS_POINT">Access Point</option>
              </select>
            </Field>
            <Field label="Vendor *">
              <input
                required
                value={form.vendor}
                onChange={(e) => updateField("vendor", e.target.value)}
                placeholder="Cisco / Juniper / Aruba"
                className={inputCls}
              />
            </Field>
            <Field label="Model">
              <input
                value={form.model}
                onChange={(e) => updateField("model", e.target.value)}
                placeholder="Catalyst 9300"
                className={inputCls}
              />
            </Field>
            <Field label="Campus Location *">
              <input
                required
                value={form.location}
                onChange={(e) => updateField("location", e.target.value)}
                placeholder="Engineering Block MDF"
                className={inputCls}
              />
            </Field>
            <Field label="Management Protocol *">
              <select
                value={form.managementProtocol}
                onChange={(e) => updateField("managementProtocol", e.target.value)}
                className={inputCls}
              >
                <option value="SNMP">SNMP</option>
                <option value="NETCONF">NETCONF</option>
                <option value="RESTCONF">RESTCONF</option>
                <option value="MULTI">MULTI (SNMP + NETCONF + RESTCONF)</option>
              </select>
            </Field>
          </div>

          <label className="flex items-center gap-2.5 p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950/60 cursor-pointer">
            <input
              type="checkbox"
              checked={form.simulationMode}
              onChange={(e) => updateField("simulationMode", e.target.checked)}
              className="rounded border-slate-400"
            />
            <div>
              <div className="text-sm font-medium">Lab Simulation Mode</div>
              <div className="text-xs text-slate-500 dark:text-slate-400">
                Explicitly marks telemetry as simulated when physical lab gear is offline.
              </div>
            </div>
          </label>

          {/* Protocol Credentials (leave blank on edit to preserve existing encrypted secret) */}
          <div className="pt-2 border-t border-slate-200 dark:border-slate-800">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">
              Protocol Settings (Credentials Encrypted at Rest)
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <Field label="SNMP Version">
                <select
                  value={form.snmpVersion}
                  onChange={(e) => updateField("snmpVersion", e.target.value)}
                  className={inputCls}
                >
                  <option value="v2c">SNMPv2c</option>
                  <option value="v3">SNMPv3</option>
                </select>
              </Field>
              <Field label="SNMP Port">
                <input
                  type="number"
                  value={form.snmpPort}
                  onChange={(e) => updateField("snmpPort", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label={device ? "SNMP Community (leave blank to keep)" : "SNMP Community"}>
                <input
                  type="password"
                  value={form.snmpCommunity}
                  onChange={(e) => updateField("snmpCommunity", e.target.value)}
                  placeholder={device?.snmpCommunityMasked || "campus-ro"}
                  className={inputCls}
                />
              </Field>
              <Field label="NETCONF Port">
                <input
                  type="number"
                  value={form.netconfPort}
                  onChange={(e) => updateField("netconfPort", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label="NETCONF Username">
                <input
                  value={form.netconfUsername}
                  onChange={(e) => updateField("netconfUsername", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label="NETCONF Password">
                <input
                  type="password"
                  value={form.netconfPassword}
                  onChange={(e) => updateField("netconfPassword", e.target.value)}
                  placeholder={device?.netconfPasswordMasked || "••••••••"}
                  className={inputCls}
                />
              </Field>
              <Field label="RESTCONF Base URL">
                <input
                  value={form.restconfBaseUrl}
                  onChange={(e) => updateField("restconfBaseUrl", e.target.value)}
                  placeholder="https://10.10.20.5/restconf"
                  className={inputCls}
                />
              </Field>
              <Field label="RESTCONF Username">
                <input
                  value={form.restconfUsername}
                  onChange={(e) => updateField("restconfUsername", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label="RESTCONF Password">
                <input
                  type="password"
                  value={form.restconfPassword}
                  onChange={(e) => updateField("restconfPassword", e.target.value)}
                  placeholder={device?.restconfPasswordMasked || "••••••••"}
                  className={inputCls}
                />
              </Field>
            </div>
          </div>

          {/* Thresholds */}
          <div className="pt-2 border-t border-slate-200 dark:border-slate-800">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">
              Alert Thresholds (%)
            </h3>
            <div className="grid grid-cols-3 gap-3">
              <Field label="CPU %">
                <input
                  type="number"
                  min="1"
                  max="100"
                  value={form.cpuThreshold}
                  onChange={(e) => updateField("cpuThreshold", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label="Memory %">
                <input
                  type="number"
                  min="1"
                  max="100"
                  value={form.memoryThreshold}
                  onChange={(e) => updateField("memoryThreshold", e.target.value)}
                  className={inputCls}
                />
              </Field>
              <Field label="Bandwidth %">
                <input
                  type="number"
                  min="1"
                  max="100"
                  value={form.bandwidthThreshold}
                  onChange={(e) => updateField("bandwidthThreshold", e.target.value)}
                  className={inputCls}
                />
              </Field>
            </div>
          </div>

          <div className="flex justify-end gap-3 pt-4 border-t border-slate-200 dark:border-slate-800">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-sm font-medium border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 rounded-xl text-sm font-semibold bg-sky-600 hover:bg-sky-500 text-white disabled:opacity-60"
            >
              {submitting ? "Saving..." : device ? "Save Changes" : "Create Device"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function Field({ label, children }) {
  return (
    <label className="block space-y-1">
      <span className="text-xs font-medium text-slate-600 dark:text-slate-300">{label}</span>
      {children}
    </label>
  );
}

const inputCls =
  "w-full px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-950 focus:outline-none focus:ring-2 focus:ring-sky-500/40";
