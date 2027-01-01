
import { useEffect, useState } from "react";
import { BrowserRouter, Routes, Route } from "react-router-dom";

import Sidebar from "./components/Sidebar";
import Topbar from "./components/Topbar";
import AIChatWidget from "./components/AIChatWidget";

import Dashboard from "./pages/Dashboard";
import PullRequests from "./pages/PullRequests";
import Findings from "./pages/Findings";
import Recommendations from "./pages/Recommendations";
import Analytics from "./pages/Analytics";
import Security from "./pages/Security";
import CrossRepository from "./pages/CrossRepository";
import GitWorkspace from "./pages/GitWorkspace";

import Login from "./pages/Login";
import ProtectedRoute from "./components/ProtectedRoute";

import Account from "./pages/Account";
import Settings from "./pages/Settings";

import Repositories from "./pages/Repositories";
import TeamQuality from "./pages/TeamQuality";
import DeveloperActivity from "./pages/DeveloperActivity";

import api from "./services/api";

import "./App.css";
import "./theme.css";

function AppLayout() {
  const [theme, setTheme] = useState(
    () => localStorage.getItem("codelens-theme") || "light"
  );

  useEffect(() => {
    let active = true;

    api.get("/settings/me")
      .then(({ data }) => {
        if (!active) return;

        const savedTheme =
          data.themePreference === "dark" ? "dark" : "light";

        setTheme(savedTheme);
        localStorage.setItem("codelens-theme", savedTheme);
      })
      .catch(() => {});

    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    localStorage.setItem("codelens-theme", theme);
  }, [theme]);

  const toggleTheme = () => {
    setTheme(current =>
      current === "light" ? "dark" : "light"
    );
  };

  return (
    <div className="app-layout" data-theme={theme}>
      <Sidebar collapsed />

      <main className="main-area sidebar-collapsed">
        <Topbar
          theme={theme}
          onToggleTheme={toggleTheme}
        />

        <Routes>
          <Route path="/" element={<Dashboard />} />

          <Route
            path="/pull-requests"
            element={<PullRequests />}
          />

          <Route path="/findings" element={<Findings />} />

          <Route
            path="/recommendations"
            element={<Recommendations />}
          />

          <Route path="/analytics" element={<Analytics />} />

          <Route path="/security" element={<Security />} />
          <Route path="/cross-repository" element={<CrossRepository />} />
          <Route path="/git-workspace" element={<GitWorkspace />} />

          <Route path="/account" element={<Account />} />

          <Route
            path="/repositories"
            element={<Repositories />}
          />

          <Route
            path="/team-quality"
            element={<TeamQuality />}
          />

          <Route
            path="/developer-activity"
            element={<DeveloperActivity />}
          />

          <Route
            path="/settings"
            element={
              <Settings
                theme={theme}
                onThemeChange={setTheme}
              />
            }
          />
        </Routes>
      </main>

      <AIChatWidget />
    </div>
  );
}

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />

        <Route element={<ProtectedRoute />}>
          <Route path="/*" element={<AppLayout />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
