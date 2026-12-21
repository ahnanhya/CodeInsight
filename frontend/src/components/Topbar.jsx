
import { useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";

import {
  Bell,
  Search,
  CircleUserRound,
  Sun,
  Moon,
  PanelLeftOpen,
  LogOut,
  Settings,
  UserRound,
  ChevronDown
} from "lucide-react";

const pageTitles = {
  "/": "Dashboard",
  "/pull-requests": "Pull Requests",
  "/findings": "Code Findings",
  "/recommendations": "AI Recommendations",
  "/analytics": "Analytics",
  "/repositories": "Repositories",
  "/team-quality": "Team Quality",
  "/account": "Account",
  "/settings": "Settings",
};

function Topbar({
  theme,
  onToggleTheme,
  sidebarCollapsed,
  onToggleSidebar
}) {
  const location = useLocation();
  const navigate = useNavigate();

  const [profileOpen, setProfileOpen] = useState(false);

  const title = pageTitles[location.pathname] || "CodeInsight";

  // Get the logged-in user's information.
  const currentUser = (() => {
   try {
     return JSON.parse(
       sessionStorage.getItem("codelens_user") || "{}"
     );
   } catch {
     return {};
   }
  })();

  const username = currentUser.username || "Developer";
  const email = currentUser.email || "Administrator";

  const handleLogout = () => {
    sessionStorage.removeItem("codelens_token");
    sessionStorage.removeItem("codelens_user");

    setProfileOpen(false);
    navigate("/login", { replace: true });
  };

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
          <span>AI Code Review & Project Analysis</span>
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

        <button
          className="icon-button"
          title="Notifications"
          aria-label="Notifications"
        >
          <Bell size={19} />
        </button>

        <div className="profile-container">
          <button
            className="profile profile-trigger"
            onClick={() => setProfileOpen(!profileOpen)}
            aria-label="Open user menu"
            aria-expanded={profileOpen}
          >
            <CircleUserRound size={29} />

            <div className="profile-info">
              <strong>{username}</strong>
              <span>{email}</span>
            </div>

            <ChevronDown size={15} />
          </button>

          {profileOpen && (
            <div className="profile-dropdown">

              <div className="profile-dropdown-header">
                <CircleUserRound size={35} />
                <div>
                  <strong>{username}</strong>
                  <span>{email}</span>
                </div>
              </div>

              <div className="profile-dropdown-divider" />

              <button
                className="profile-menu-item"
                onClick={() => {
                  setProfileOpen(false);
                  navigate("/account");
                }}
              >
                <UserRound size={17} />
                <span>Account</span>
              </button>

              <button
                className="profile-menu-item"
                onClick={() => {
                  setProfileOpen(false);
                  navigate("/settings");
                }}
              >
                <Settings size={17} />
                <span>Settings</span>
              </button>

              <div className="profile-dropdown-divider" />

              <button
                className="profile-menu-item logout-item"
                onClick={handleLogout}
              >
                <LogOut size={17} />
                <span>Log out</span>
              </button>

            </div>
          )}
        </div>
      </div>
    </header>
  );
}

export default Topbar;
