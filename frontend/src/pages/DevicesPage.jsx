import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { Edit2, Eye, Plus, Search, Trash2 } from "lucide-react";
import { deviceApi } from "../api/nmsApi";
import { useAuth } from "../context/AuthContext";
import { StatusBadge } from "../components/StatusBadge";
import DeviceFormModal from "../components/DeviceFormModal";

export default function DevicesPage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [devices, setDevices] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [search, setSearch] = useState(searchParams.get("search") || "");
  const [statusFilter, setStatusFilter] = useState("");
  const [typeFilter, setTypeFilter] = useState("");
  const [protocolFilter, setProtocolFilter] = useState("");

  const [modalOpen, setModalOpen] = useState(false);
  const [editingDevice, setEditingDevice] = useState(null);

  const canModify = user?.role === "ROLE_ADMIN" || user?.role === "ROLE_OPERATOR";
  const isAdmin = user?.role === "ROLE_ADMIN";

  const fetchDevices = async () => {
    setLoading(true);
    setError("");
    try {
      const params = { size: 50 };
      if (search.trim()) params.search = search.trim();
      if (statusFilter) params.status = statusFilter;
      if (typeFilter) params.deviceType = typeFilter;
      if (protocolFilter) params.protocol = protocolFilter;
      const data = await deviceApi.list(params);
      setDevices(data.content || []);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load network devices");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const querySearch = searchParams.get("search") || "";
    if (querySearch !== search) setSearch(querySearch);
  }, [searchParams]);

  useEffect(() => {
    fetchDevices();
  }, [statusFilter, typeFilter, protocolFilter, searchParams]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    if (search.trim()) {
      setSearchParams({ search: search.trim() });
    } else {
      setSearchParams({});
    }
    fetchDevices();
  };

  const handleSaveDevice = async (payload) => {
    if (editingDevice) {
      await deviceApi.update(editingDevice.id, payload);
    } else {
      await deviceApi.create(payload);
    }
    await fetchDevices();
  };

  const handleDelete = async (device) => {
    if (!window.confirm(`Delete device "${device.deviceName}" (${device.ipAddress})?`)) return;
    try {
      await deviceApi.remove(device.id);
      await fetchDevices();
    } catch (err) {
      setError(err.response?.data?.message || "Failed to delete device");
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Network Device Management</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Inventory, protocol configuration, encrypted credentials, and threshold limits.
          </p>
        </div>
        {canModify && (
          <button
            type="button"
            onClick={() => {
              setEditingDevice(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-semibold bg-sky-600 hover:bg-sky-500 text-white"
          >
            <Plus className="w-4 h-4" />
            Add Device
          </button>
        )}
      </div>

      {/* Filters */}
      <form
        onSubmit={handleSearchSubmit}
        className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 p-4"
      >
        <div className="relative lg:col-span-2">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Filter by code, name, IP, vendor, location..."
            className="w-full pl-9 pr-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
          />
        </div>
        <select
          value={typeFilter}
          onChange={(e) => setTypeFilter(e.target.value)}
          className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
        >
          <option value="">All Device Types</option>
          <option value="ROUTER">Router</option>
          <option value="SWITCH">Switch</option>
          <option value="FIREWALL">Firewall</option>
          <option value="ACCESS_POINT">Access Point</option>
        </select>
        <select
          value={protocolFilter}
          onChange={(e) => setProtocolFilter(e.target.value)}
          className="px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
        >
          <option value="">All Protocols</option>
          <option value="SNMP">SNMP</option>
          <option value="NETCONF">NETCONF</option>
          <option value="RESTCONF">RESTCONF</option>
          <option value="MULTI">MULTI</option>
        </select>
        <div className="flex gap-2">
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="flex-1 px-3 py-2 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-950"
          >
            <option value="">All Statuses</option>
            <option value="ONLINE">Online</option>
            <option value="OFFLINE">Offline</option>
            <option value="DEGRADED">Degraded</option>
            <option value="UNKNOWN">Unknown</option>
          </select>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl text-sm font-medium bg-slate-900 dark:bg-slate-800 text-white hover:bg-slate-700"
          >
            Apply
          </button>
        </div>
      </form>

      {error && (
        <div className="p-4 rounded-xl bg-rose-500/15 border border-rose-500/30 text-rose-500 text-sm">
          {error}
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/75 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="text-xs uppercase text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950/60">
              <tr>
                <th className="px-4 py-3">Device</th>
                <th className="px-4 py-3">IP Address</th>
                <th className="px-4 py-3">Type / Vendor</th>
                <th className="px-4 py-3">Location</th>
                <th className="px-4 py-3">Protocol</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Mode</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {loading ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-slate-500">
                    Loading devices...
                  </td>
                </tr>
              ) : devices.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-8 text-center text-slate-500">
                    No matching devices found.
                  </td>
                </tr>
              ) : (
                devices.map((d) => (
                  <tr key={d.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                    <td className="px-4 py-3">
                      <div className="font-semibold">{d.deviceName}</div>
                      <div className="text-xs text-slate-400">{d.deviceCode}</div>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{d.ipAddress}</td>
                    <td className="px-4 py-3">
                      <div>{d.deviceType}</div>
                      <div className="text-xs text-slate-400">
                        {d.vendor} {d.model || ""}
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs">{d.location}</td>
                    <td className="px-4 py-3 font-medium">{d.managementProtocol}</td>
                    <td className="px-4 py-3">
                      <StatusBadge value={d.status} />
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge value={d.simulationMode ? "SIMULATED" : "LIVE"} />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex items-center gap-1.5">
                        <Link
                          to={`/devices/${d.id}`}
                          title="View Details"
                          className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-slate-800 text-sky-500"
                        >
                          <Eye className="w-4 h-4" />
                        </Link>
                        {canModify && (
                          <button
                            type="button"
                            title="Edit Device"
                            onClick={() => {
                              setEditingDevice(d);
                              setModalOpen(true);
                            }}
                            className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-slate-800 text-amber-500"
                          >
                            <Edit2 className="w-4 h-4" />
                          </button>
                        )}
                        {isAdmin && (
                          <button
                            type="button"
                            title="Delete Device"
                            onClick={() => handleDelete(d)}
                            className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-slate-800 text-rose-500"
                          >
                            <Trash2 className="w-4 h-4" />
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

      <DeviceFormModal
        open={modalOpen}
        device={editingDevice}
        onClose={() => setModalOpen(false)}
        onSave={handleSaveDevice}
      />
    </div>
  );
}
