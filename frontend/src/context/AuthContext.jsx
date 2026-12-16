import { createContext, useContext, useEffect, useState } from "react";
import { authApi } from "../api/nmsApi";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem("scnms_user");
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem("scnms_token")));

  useEffect(() => {
    const token = localStorage.getItem("scnms_token");
    if (!token) {
      setLoading(false);
      return;
    }
    authApi
      .me()
      .then((profile) => {
        setUser(profile);
        localStorage.setItem("scnms_user", JSON.stringify(profile));
      })
      .catch(() => {
        localStorage.removeItem("scnms_token");
        localStorage.removeItem("scnms_user");
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const login = async (username, password) => {
    const data = await authApi.login({ username, password });
    localStorage.setItem("scnms_token", data.token);
    localStorage.setItem("scnms_user", JSON.stringify(data.user));
    setUser(data.user);
    return data.user;
  };

  const logout = () => {
    localStorage.removeItem("scnms_token");
    localStorage.removeItem("scnms_user");
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, loading, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
