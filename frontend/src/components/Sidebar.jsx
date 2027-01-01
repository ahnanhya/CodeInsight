
import { useState } from "react";
import { NavLink } from "react-router-dom";

import {
  LayoutDashboard,
  GitPullRequest,
  Bug,
  Sparkles,
  ChartNoAxesCombined,
  Code2,
  FolderGit2,
  Users,
  Activity,
  ShieldCheck,
  GitBranch,
  GitCompareArrows
} from "lucide-react";

const menuItems = [
  {
    name: "Dashboard",
    path: "/",
    icon: LayoutDashboard
  },
  {
    name: "Pull Requests",
    path: "/pull-requests",
    icon: GitPullRequest
  },
  {
    name: "Repositories",
    path: "/repositories",
    icon: FolderGit2
  },
  {
    name: "Team Quality",
    path: "/team-quality",
    icon: Users
  },
  {
    name: "Code Findings",
    path: "/findings",
    icon: Bug
  },
  {
    name: "AI Recommendations",
    path: "/recommendations",
    icon: Sparkles
  },
  {
    name: "Security Intelligence",
    path: "/security",
    icon: ShieldCheck
  },
  { name: "Cross-Repository", path: "/cross-repository", icon: GitCompareArrows },
  { name: "Git Operations", path: "/git-workspace", icon: GitBranch },
  {
    name: "Analytics",
    path: "/analytics",
    icon: ChartNoAxesCombined
  },
  {
    name: "Developer Activity",
    path: "/developer-activity",
    icon: Activity
  }
];

function Sidebar({ collapsed }) {
  const [hovered, setHovered] = useState(false);

  const minimized = collapsed && !hovered;

  return (
    <aside
      className={`sidebar ${collapsed ? "collapsed" : ""} ${
        collapsed && hovered ? "hover-expanded" : ""
      }`}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onFocus={() => setHovered(true)}
      onBlur={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget)) {
          setHovered(false);
        }
      }}
    >
      <div className="brand">
        <div className="brand-icon">
          <Code2 size={25} />
        </div>

        {!minimized && (
          <div>
            <h2>CodeInsight</h2>
            <span>AI Project Analyser</span>
          </div>
        )}
      </div>

      {!minimized && (
        <div className="sidebar-section-label">
          WORKSPACE
        </div>
      )}

      <nav className="sidebar-nav">
        {menuItems.map((item) => {
          const Icon = item.icon;

          return (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === "/"}
              title={minimized ? item.name : ""}
              className={({ isActive }) =>
                `nav-link ${isActive ? "active" : ""}`
              }
            >
              <Icon size={19} />

              {!minimized && (
                <span>{item.name}</span>
              )}
            </NavLink>
          );
        })}
      </nav>

      <div className="sidebar-bottom">
        {!minimized && <p>© 2026 CodeInsight</p>}
      </div>
    </aside>
  );
}

export default Sidebar;
