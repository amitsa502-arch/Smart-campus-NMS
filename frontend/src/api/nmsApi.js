import apiClient from "./client";

export const authApi = {
  login: (payload) => apiClient.post("/auth/login", payload).then((r) => r.data),
  me: () => apiClient.get("/auth/me").then((r) => r.data),
  listUsers: () => apiClient.get("/auth/users").then((r) => r.data),
  createUser: (payload) => apiClient.post("/auth/users", payload).then((r) => r.data),
};

export const dashboardApi = {
  overview: () => apiClient.get("/dashboard/overview").then((r) => r.data),
  events: (params) => apiClient.get("/events", { params }).then((r) => r.data),
  auditLogs: (params) => apiClient.get("/audit-logs", { params }).then((r) => r.data),
};

export const deviceApi = {
  list: (params) => apiClient.get("/devices", { params }).then((r) => r.data),
  summary: () => apiClient.get("/devices/summary").then((r) => r.data),
  get: (id) => apiClient.get(`/devices/${id}`).then((r) => r.data),
  create: (payload) => apiClient.post("/devices", payload).then((r) => r.data),
  update: (id, payload) => apiClient.put(`/devices/${id}`, payload).then((r) => r.data),
  remove: (id) => apiClient.delete(`/devices/${id}`),
  metrics: (id, limit = 30) =>
    apiClient.get(`/devices/${id}/metrics`, { params: { limit } }).then((r) => r.data),
};

export const alarmApi = {
  list: (params) => apiClient.get("/alarms", { params }).then((r) => r.data),
  acknowledge: (id) => apiClient.post(`/alarms/${id}/acknowledge`).then((r) => r.data),
  assign: (id, assignee) =>
    apiClient.post(`/alarms/${id}/assign`, { assignee }).then((r) => r.data),
  resolve: (id, resolutionDetails) =>
    apiClient.post(`/alarms/${id}/resolve`, { resolutionDetails }).then((r) => r.data),
  close: (id) => apiClient.post(`/alarms/${id}/close`).then((r) => r.data),
};

export const protocolApi = {
  pollSnmp: (deviceId) => apiClient.post(`/protocols/snmp/${deviceId}/poll`).then((r) => r.data),
  netconfGetConfig: (deviceId, filter) =>
    apiClient.post(`/protocols/netconf/${deviceId}/get-config`, { filter }).then((r) => r.data),
  netconfGet: (deviceId, filter) =>
    apiClient.post(`/protocols/netconf/${deviceId}/get`, { filter }).then((r) => r.data),
  netconfTest: (deviceId) =>
    apiClient.post(`/protocols/netconf/${deviceId}/test-connection`).then((r) => r.data),
  restconfQuery: (deviceId, path) =>
    apiClient.post(`/protocols/restconf/${deviceId}/query`, { path }).then((r) => r.data),
  restconfModify: (deviceId, method, path, payload) =>
    apiClient
      .post(`/protocols/restconf/${deviceId}/config`, { method, path, payload })
      .then((r) => r.data),
  openNmsStatus: () => apiClient.get("/protocols/opennms/status").then((r) => r.data),
};
