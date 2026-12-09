
import { useLocation } from "react-router-dom";
import {
  Bell,
  Search,
  CircleUserRound,
  Sun,
  Moon,
  PanelLeftOpen
} from "lucide-react";

const pageTitles = {
  "/": "Dashboard",
  "/pull-requests": "Pull Requests",
  "/findings": "Code Findings",
  "/recommendations": "AI Recommendations",
  "/analytics": "Analytics",
};

function Topbar({
  theme,
  onToggleTheme,
  sidebarCollapsed,
  onToggleSidebar
}) {
  const location = useLocation();
  const title = pageTitles[location.pathname] || "CodeLens";

  return (
    <header className="topbar">
      <div className="topbar-left">
        {sidebarCollapsed && (
          <button
            className="icon-button sidebar-expand-button"
            onClick={onToggleSidebar}
            title="Expand sidebar"
            aria-label="Expand sidebar"
          >
            <PanelLeftOpen size={20} />
          </button>
        )}

        <div>
          <span className="breadcrumb">Workspace /</span>
          <h1>{title}</h1>
        </div>
      </div>

      <div className="topbar-actions">
        <div className="topbar-search">
          <Search size={17} />
          <span>AI Code Review System</span>
        </div>

        <button
          className="icon-button theme-toggle"
          onClick={onToggleTheme}
          title={`Switch to ${theme === "light" ? "dark" : "light"} theme`}
          aria-label="Toggle theme"
        >
          {theme === "light"
            ? <Moon size={19} />
            : <Sun size={19} />
          }
        </button>

        <button className="icon-button" title="Notifications">
          <Bell size={19} />
        </button>

        <div className="profile">
          <CircleUserRound size={29} />
          <div>
            <strong>Developer</strong>
            <span>Administrator</span>
          </div>
        </div>
      </div>
    </header>
  );
}

export default Topbar;
