
import { useLocation } from "react-router-dom";
import { Bell, Search, CircleUserRound } from "lucide-react";

const pageTitles = {
  "/": "Dashboard",
  "/pull-requests": "Pull Requests",
  "/findings": "Code Findings",
  "/recommendations": "AI Recommendations",
  "/analytics": "Analytics",
};

function Topbar() {
  const location = useLocation();
  const title = pageTitles[location.pathname] || "CodeLens";

  return (
    <header className="topbar">
      <div>
        <span className="breadcrumb">Workspace /</span>
        <h1>{title}</h1>
      </div>

      <div className="topbar-actions">
        <div className="topbar-search">
          <Search size={17} />
          <span>AI Code Review System</span>
        </div>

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
