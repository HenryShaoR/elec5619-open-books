import { ApiError } from "./auth";

interface GraphQLResponse<T> {
  data?: T;
  errors?: Array<{ message: string; locations?: unknown[]; path?: string[] }>;
}

export async function graphqlRequest<T>(
  query: string,
  variables?: Record<string, unknown>,
): Promise<T> {
  let response: Response;
  try {
    response = await fetch("/api/graphql", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      credentials: "include",
      body: JSON.stringify({ query, variables }),
    });
  } catch {
    throw new ApiError(0, "Can't reach the server. Is the backend running?");
  }

  if (!response.ok) {
    throw new ApiError(
      response.status,
      `GraphQL HTTP error: ${response.statusText || response.status}`,
    );
  }

  const result: GraphQLResponse<T> = await response.json();
  if (result.errors && result.errors.length > 0) {
    throw new ApiError(400, result.errors[0].message);
  }

  if (!result.data) {
    throw new ApiError(500, "GraphQL query returned no data");
  }

  return result.data;
}
