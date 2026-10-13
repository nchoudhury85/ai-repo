import { createApiClient } from "./createApiClient";
import { TRANSACTION_API_BASE_URL } from "./config";

// Same as dashboardClient: Bearer-token only, silent refresh on 401 handled by the factory.
export const transactionClient = createApiClient(TRANSACTION_API_BASE_URL);
