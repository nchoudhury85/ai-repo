// One place for service origins. By default everything goes through the API gateway
// (gateway-service, https://localhost:8440), which routes by path to auth / dashboard /
// transaction. Each can still be pointed straight at a service by setting its own variable,
// e.g. to run without the gateway during debugging.
const GATEWAY = import.meta.env.VITE_API_BASE_URL || "https://localhost:8440";
export const AUTH_API_BASE_URL = GATEWAY;
export const DASHBOARD_API_BASE_URL = import.meta.env.VITE_DASHBOARD_API_BASE_URL || GATEWAY;
export const TRANSACTION_API_BASE_URL = import.meta.env.VITE_TRANSACTION_API_BASE_URL || GATEWAY;
