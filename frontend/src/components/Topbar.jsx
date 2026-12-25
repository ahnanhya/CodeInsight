
import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";

import {
  Bell,
  LoaderCircle,
  Search,
  CircleUserRound,
  Sun,
  Moon,
  LogOut,
  Settings,
  UserRound,
  ChevronDown
} from "lucide-react";
import api from "../services/api";

const pageEntries = [
  { label: "Dashboard", path: "/" },
  { label: "Pull Requests", path: "/pull-requests" },
  { label: "Repositories", path: "/repositories" },
  { label: "Team Quality", path: "/team-quality" },
  { label: "Code Findings", path: "/findings" },
  { label: "AI Recommendations", path: "/recommendations" },
  { label: "Security Intelligence", path: "/security" },
  { label: "Analytics", path: "/analytics" },
  { label: "Developer Activity", path: "/developer-activity" },
];

function getSearchResults(data, query) {
  const matches = (value) => String(value || "").toLowerCase().includes(query);
  const results = pageEntries
    .filter((page) => matches(page.label))
    .map((page) => ({ ...page, type: "Page", detail: "Open page" }));

  data.repositories.forEach((repository) => {
    if (matches([
      repository.fullName,
      repository.description,
      repository.defaultBranch,
    ].join(" "))) {
      results.push({
        label: repository.fullName || repository.repoName,
        detail: `Repository · ${repository.visibility || "Connected"}`,
        type: "Repository",
        path: "/repositories",
        searchValue: repository.fullName || repository.repoName,
      });
    }
  });

  data.reviews.forEach((review) => {
    if (matches([
      review.repositoryName,
      review.pullRequestNumber,
      review.status,
    ].join(" "))) {
      results.push({
        label: review.pullRequestNumber
          ? `Pull request #${review.pullRequestNumber}`
          : review.repositoryName || "Repository review",
        detail: `${review.repositoryName || "Review"} · ${review.status || "Unknown status"}`,
        type: "Review",
        path: "/pull-requests",
        searchValue: review.pullRequestNumber
          ? String(review.pullRequestNumber)
          : review.repositoryName,
      });
    }
  });

  data.findings.forEach((finding) => {
    const repositoryName = finding.codeReview?.repositoryName;
    if (matches([
      finding.issueType,
      finding.description,
      finding.fileName,
      finding.severity,
      finding.language,
      repositoryName,
    ].join(" "))) {
      results.push({
        label: finding.issueType || "Code finding",
        detail: [finding.fileName, repositoryName, finding.severity]
          .filter(Boolean)
          .join(" · "),
        type: "Finding",
        path: "/findings",
        searchValue: finding.fileName || finding.issueType,
      });
    }
  });

  return results.slice(0, 8);
}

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
  "/developer-activity": "Developer Activity",
};

function Topbar({ theme, onToggleTheme }) {
  const location = useLocation();
  const navigate = useNavigate();

  const [profileOpen, setProfileOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");
  const [searchResults, setSearchResults] = useState([]);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchLoading, setSearchLoading] = useState(false);
  const [searchError, setSearchError] = useState("");
  const searchDataRef = useRef(null);
  const searchContainerRef = useRef(null);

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

  useEffect(() => {
    const query = searchQuery.trim().toLowerCase();
    if (query.length < 2) {
      return undefined;
    }

    let active = true;

    const timeout = window.setTimeout(async () => {
      let request = searchDataRef.current;
      try {
        if (!request) {
          request = Promise.all([
            api.get("/repositories"),
            api.get("/reviews"),
            api.get("/findings"),
          ]).then(([repositories, reviews, findings]) => ({
            repositories: Array.isArray(repositories.data) ? repositories.data : [],
            reviews: Array.isArray(reviews.data) ? reviews.data : [],
            findings: Array.isArray(findings.data) ? findings.data : [],
          }));
          searchDataRef.current = request;
        }

        const data = await request;
        if (active) {
          setSearchResults(getSearchResults(data, query));
        }
      } catch {
        if (searchDataRef.current === request) {
          searchDataRef.current = null;
        }
        if (active) {
          setSearchError("Search is temporarily unavailable. Try again.");
        }
      } finally {
        if (active) {
          setSearchLoading(false);
        }
      }
    }, 250);

    return () => {
      active = false;
      window.clearTimeout(timeout);
    };
  }, [searchQuery]);

  useEffect(() => {
    const handlePointerDown = (event) => {
      if (!searchContainerRef.current?.contains(event.target)) {
        setSearchOpen(false);
      }
    };

    document.addEventListener("mousedown", handlePointerDown);
    return () => document.removeEventListener("mousedown", handlePointerDown);
  }, []);

  const handleLogout = () => {
    sessionStorage.removeItem("codelens_token");
    sessionStorage.removeItem("codelens_user");

    setProfileOpen(false);
    navigate("/login", { replace: true });
  };

  const handleSearchChange = (event) => {
    const value = event.target.value;
    setSearchQuery(value);
    setSearchResults([]);
    setSearchOpen(true);
    setSearchLoading(value.trim().length >= 2);
    setSearchError("");
  };

  return (
    <header className="topbar">
      <div className="topbar-left">
        <div>
          <span className="breadcrumb">Workspace /</span>
          <h1>{title}</h1>
        </div>
      </div>

      <div className="topbar-actions">
        <div className="topbar-search-container" ref={searchContainerRef}>
          <div className="topbar-search">
            <Search size={17} aria-hidden="true" />
            <input
              type="search"
              value={searchQuery}
              onChange={handleSearchChange}
              onFocus={() => setSearchOpen(true)}
              onKeyDown={(event) => {
                if (event.key === "Escape") {
                  setSearchOpen(false);
                  event.currentTarget.blur();
                }
              }}
              placeholder="Search workspace..."
              aria-label="Search workspace"
              aria-expanded={searchOpen && searchQuery.trim().length >= 2}
              aria-controls="topbar-search-results"
              aria-autocomplete="list"
            />
          </div>

          {searchOpen && searchQuery.trim().length >= 2 && (
            <div
              className="topbar-search-results"
              id="topbar-search-results"
              role="listbox"
              aria-label="Search results"
            >
              {searchLoading ? (
                <div className="topbar-search-message">
                  <LoaderCircle size={15} className="topbar-search-spinner" />
                  Searching...
                </div>
              ) : searchError ? (
                <div className="topbar-search-message error">{searchError}</div>
              ) : searchResults.length === 0 ? (
                <div className="topbar-search-message">No matches found.</div>
              ) : (
                searchResults.map((result, index) => (
                  <button
                    className="topbar-search-result"
                    key={`${result.type}-${result.path}-${index}`}
                    type="button"
                    role="option"
                    aria-selected="false"
                    onClick={() => {
                      setSearchOpen(false);
                      setSearchQuery("");
                      navigate(result.path, {
                        state: { globalSearch: result.searchValue || "" },
                      });
                    }}
                  >
                    <span className="topbar-search-result-copy">
                      <strong>{result.label}</strong>
                      <small>{result.detail}</small>
                    </span>
                    <span className="topbar-search-result-type">{result.type}</span>
                  </button>
                ))
              )}
            </div>
          )}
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
