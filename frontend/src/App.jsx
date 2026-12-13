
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

import Login from "./pages/Login";
import ProtectedRoute from "./components/ProtectedRoute";

import "./App.css";
import "./theme.css";

function AppLayout() {
  const [theme, setTheme] = useState(
    () => localStorage.getItem("codelens-theme") || "light"
  );

  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);

  useEffect(() => {
    localStorage.setItem("codelens-theme", theme);
  }, [theme]);

  const toggleTheme = () => {
    setTheme((current) => current === "light" ? "dark" : "light");
  };

  const toggleSidebar = () => {
    setSidebarCollapsed((current) => !current);
  };

  return (
    <div className="app-layout" data-theme={theme}>
      <Sidebar
        collapsed={sidebarCollapsed}
        onToggle={toggleSidebar}
      />

      <main className={`main-area ${sidebarCollapsed ? "sidebar-collapsed" : ""}`}>
        <Topbar
          theme={theme}
          onToggleTheme={toggleTheme}
          sidebarCollapsed={sidebarCollapsed}
          onToggleSidebar={toggleSidebar}
        />

        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/pull-requests" element={<PullRequests />} />
          <Route path="/findings" element={<Findings />} />
          <Route path="/recommendations" element={<Recommendations />} />
          <Route path="/analytics" element={<Analytics />} />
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
