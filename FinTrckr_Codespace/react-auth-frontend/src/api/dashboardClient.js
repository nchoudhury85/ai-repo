import { createApiClient } from "./createApiClient";
import { DASHBOARD_API_BASE_URL } from "./config";

// Bearer-token only — no cookies cross to this service (its CORS config has
// allowCredentials=false), so withCredentials stays off. A 401 here transparently refreshes
// the access token via Auth Service and replays the request.
export const dashboardClient = createApiClient(DASHBOARD_API_BASE_URL);
