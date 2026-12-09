
import { NavLink } from "react-router-dom";
import {
  LayoutDashboard,
  GitPullRequest,
  Bug,
  Sparkles,
  ChartNoAxesCombined,
  Code2,
  ShieldCheck,
} from "lucide-react";

const menuItems = [
  { name: "Dashboard", path: "/", icon: LayoutDashboard },
  { name: "Pull Requests", path: "/pull-requests", icon: GitPullRequest },
  { name: "Code Findings", path: "/findings", icon: Bug },
  { name: "AI Recommendations", path: "/recommendations", icon: Sparkles },
  { name: "Analytics", path: "/analytics", icon: ChartNoAxesCombined },
];

function Sidebar() {
  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="brand-icon">
          <Code2 size={25} />
        </div>
        <div>
          <h2>CodeLens</h2>
          <span>AI Code Intelligence</span>
        </div>
      </div>

      <div className="sidebar-section-label">WORKSPACE</div>

      <nav className="sidebar-nav">
        {menuItems.map((item) => {
          const Icon = item.icon;

          return (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === "/"}
              className={({ isActive }) =>
                `nav-link ${isActive ? "active" : ""}`
              }
            >
              <Icon size={19} />
              <span>{item.name}</span>
            </NavLink>
          );
        })}
      </nav>

      <div className="sidebar-bottom">
        <div className="sidebar-status">
          <ShieldCheck size={20} />
          <div>
            <strong>CodeLens AI</strong>
            <span>Monitoring workspace</span>
          </div>
        </div>
        <p>© 2026 CodeLens</p>
      </div>
    </aside>
  );
}

export default Sidebar;
