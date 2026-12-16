
import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  GitPullRequest,
  Bug,
  Sparkles,
  ChartNoAxesCombined,
  Code2,
  ShieldCheck,
  PanelLeftClose,
  PanelLeftOpen,
  FolderGit2
} from "lucide-react";

const menuItems = [
  { name: "Dashboard", path: "/", icon: LayoutDashboard },
  { name: "Pull Requests", path: "/pull-requests", icon: GitPullRequest },
  { name: "Repositories", path: "/repositories", icon: FolderGit2 },
  { name: "Code Findings", path: "/findings", icon: Bug },
  { name: "AI Recommendations", path: "/recommendations", icon: Sparkles },
  { name: "Analytics", path: "/analytics", icon: ChartNoAxesCombined },
];

function Sidebar({ collapsed, onToggle }) {
  return (
    <aside className={`sidebar ${collapsed ? "collapsed" : ""}`}>
      <div className="brand">
        <div className="brand-icon">
          <Code2 size={25} />
        </div>

        {!collapsed && (
          <div>
            <h2>CodeLens</h2>
            <span>AI Code Intelligence</span>
          </div>
        )}
      </div>

      <button
        className="sidebar-toggle"
        onClick={onToggle}
        title={collapsed ? "Expand sidebar" : "Collapse sidebar"}
        aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
      >
        {collapsed
          ? <PanelLeftOpen size={19} />
          : <PanelLeftClose size={19} />
        }
        {!collapsed && <span>Collapse menu</span>}
      </button>

      {!collapsed && (
        <div className="sidebar-section-label">WORKSPACE</div>
      )}

      <nav className="sidebar-nav">
        {menuItems.map((item) => {
          const Icon = item.icon;

          return (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === "/"}
              title={collapsed ? item.name : ""}
              className={({ isActive }) =>
                `nav-link ${isActive ? "active" : ""}`
              }
            >
              <Icon size={19} />
              {!collapsed && <span>{item.name}</span>}
            </NavLink>
          );
        })}
      </nav>

      <div className="sidebar-bottom">
        <div className="sidebar-status">
          <ShieldCheck size={20} />
          {!collapsed && (
            <div>
              <strong>CodeLens AI</strong>
              <span>Monitoring workspace</span>
            </div>
          )}
        </div>

        {!collapsed && <p>© 2026 CodeLens</p>}
      </div>
    </aside>
  );
}

export default Sidebar;
