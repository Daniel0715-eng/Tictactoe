export type User = {
  id: string;
  email: string;
  displayName: string;
};

export type AuthResult = {
  token: string;
  user: User;
};

export type Game = {
  id: string;
  board: string;
  status: 'ACTIVE' | 'X_WON' | 'O_WON' | 'DRAW';
};

const authUrl = import.meta.env.VITE_AUTH_URL ?? '';
const gameUrl = import.meta.env.VITE_GAME_URL ?? '';

async function request<T>(
  url: string,
  options: RequestInit = {},
  token?: string,
): Promise<T> {
  let response: Response;
  try {
    response = await fetch(url, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
    });
  } catch (cause) {
    if (cause instanceof TypeError) {
      throw new Error('Cannot reach the backend. Make sure the backend services are running.');
    }
    throw cause;
  }

  if (!response.ok) {
    const body: unknown = await response.json().catch(() => null);
    if (body && typeof body === 'object') {
      const errorBody = body as Record<string, unknown>;
      const message = errorBody.detail ?? errorBody.message;
      if (typeof message === 'string') throw new Error(message);
    }
    if (response.status >= 500) {
      throw new Error('The backend service is unavailable. Make sure the backend stack is running.');
    }
    throw new Error(`Request failed (${response.status}). Please try again.`);
  }
  return response.json() as Promise<T>;
}

export const authApi = {
  signup: (displayName: string, email: string, password: string) =>
    request<AuthResult>(`${authUrl}/api/auth/signup`, {
      method: 'POST',
      body: JSON.stringify({ displayName, email, password }),
    }),
  signin: (email: string, password: string) =>
    request<AuthResult>(`${authUrl}/api/auth/signin`, {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),
  googleSso: (idToken: string) =>
    request<AuthResult>(`${authUrl}/api/auth/sso/google`, {
      method: 'POST',
      body: JSON.stringify({ accessToken: idToken }),
    }),
};

export const gameApi = {
  start: (token: string) =>
    request<Game>(`${gameUrl}/api/games`, { method: 'POST' }, token),
  list: (token: string) => request<Game[]>(`${gameUrl}/api/games`, {}, token),
  move: (token: string, gameId: string, cell: number) =>
    request<Game>(
      `${gameUrl}/api/games/${gameId}/moves`,
      { method: 'POST', body: JSON.stringify({ cell }) },
      token,
    ),
};
