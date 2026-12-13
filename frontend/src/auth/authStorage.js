const TOKEN_KEY = "codelens_token";
const USER_KEY = "codelens_user";

export function getToken() {
  return sessionStorage.getItem(TOKEN_KEY);
}

export function saveAuth(token, user) {
  sessionStorage.setItem(TOKEN_KEY, token);
  if (user) {
    sessionStorage.setItem(USER_KEY, JSON.stringify(user));
  }
}

export function clearAuth() {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);
}

export function getCurrentUser() {
  const value = sessionStorage.getItem(USER_KEY);
  if (!value) return null;

  try {
    return JSON.parse(value);
  } catch {
    return null;
  }
}

export function isAuthenticated() {
  return Boolean(getToken());
}
