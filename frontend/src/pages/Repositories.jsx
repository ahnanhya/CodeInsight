import { useCallback, useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import {
  ChevronDown,
  ChevronUp,
  BarChart3,
  Eye,
  GitFork,
  Users,
  ExternalLink,
  FolderGit2,
  Plus,
  RefreshCw,
  Search,
  Trash2,
} from "lucide-react";
import api from "../services/api";
import "./Repositories.css";

function getErrorMessage(error) {
  const responseMessage =
    error?.response?.data?.message ||
    error?.response?.data?.error ||
    error?.response?.data?.detail;

  if (responseMessage) return responseMessage;

  if (error?.response?.status === 401) {
    return "The backend did not receive a valid CodeInsight session for this request. Sign in again in this same browser tab.";
  }

  if (error?.response?.status === 403) {
    return "The backend returned 403 without an explanation. Restart the backend and retry; if it continues, check that this page is calling the updated CodeInsight server at localhost:8080.";
  }

  if (error?.code === "ERR_NETWORK") {
    return "Could not reach the backend. Make sure the CodeInsight server is running.";
  }

  return error?.message || "Something went wrong. Please try again.";
}

function formatConnectedDate(value) {
  if (!value) return "Not available";
  const connectedDate = new Date(value);
  return Number.isNaN(connectedDate.getTime())
    ? "Not available"
    : connectedDate.toLocaleDateString();
}

export default function Repositories() {
  const location = useLocation();
  const [owner, setOwner] = useState("");
  const [repoName, setRepoName] = useState("");
  const [repositories, setRepositories] = useState([]);
  const [searchQuery, setSearchQuery] = useState(
    () => location.state?.globalSearch || ""
  );
  const [expandedRepositoryId, setExpandedRepositoryId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [adding, setAdding] = useState(false);
  const [pageError, setPageError] = useState("");
  const [formError, setFormError] = useState("");
  const [success, setSuccess] = useState("");
  const [insights, setInsights] = useState({});
  const [insightsLoadingId, setInsightsLoadingId] = useState(null);

  const normalizedSearchQuery = searchQuery.trim().toLowerCase();
  const filteredRepositories = repositories.filter((repo) =>
    [repo.fullName, repo.description, repo.defaultBranch, repo.visibility]
      .filter(Boolean)
      .some((value) => value.toLowerCase().includes(normalizedSearchQuery))
  );

  const loadRepositories = useCallback(async () => {
    setLoading(true);
    setPageError("");
    try {
      const response = await api.get("/repositories");
      setRepositories(Array.isArray(response.data) ? response.data : []);
    } catch (error) {
      setPageError(getErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadRepositories();
  }, [loadRepositories]);

  async function handleAddRepository(event) {
    event.preventDefault();
    setFormError("");
    setSuccess("");

    if (!owner.trim() || !repoName.trim()) {
      setFormError("Enter both the GitHub owner and repository name.");
      return;
    }

    setAdding(true);
    try {
      const response = await api.post("/repositories", {
        owner: owner.trim(),
        repoName: repoName.trim(),
      });
      setRepositories((current) => [
        response.data,
        ...current.filter((item) => item.id !== response.data.id),
      ]);
      setExpandedRepositoryId(response.data.id);
      setOwner("");
      setRepoName("");
      setSuccess("Repository connected successfully.");
    } catch (error) {
      setFormError(getErrorMessage(error));
    } finally {
      setAdding(false);
    }
  }

  async function handleLoadInsights(repo) {
    setPageError("");
    setInsightsLoadingId(repo.id);
    try {
      const response = await api.get(`/repositories/${repo.id}/insights`);
      setInsights((current) => ({ ...current, [repo.id]: response.data }));
    } catch (error) {
      setPageError(getErrorMessage(error));
    } finally {
      setInsightsLoadingId(null);
    }
  }

  async function handleRemove(id, fullName) {
    const confirmed = window.confirm(`Remove ${fullName} from CodeInsight?`);
    if (!confirmed) return;

    setPageError("");
    setSuccess("");
    try {
      await api.delete(`/repositories/${id}`);
      setRepositories((current) => current.filter((item) => item.id !== id));
      setExpandedRepositoryId((current) =>
        current === id ? null : current
      );
      setSuccess(`${fullName} was removed from CodeInsight.`);
    } catch (error) {
      setPageError(getErrorMessage(error));
    }
  }

  return (
    <div className="page-content repositories-page">
      <div className="welcome-row repositories-heading">
        <div>
          <p className="eyebrow">GITHUB WORKSPACE</p>
          <h2>Repositories</h2>
          <p className="muted">
            Connect GitHub repositories to monitor development and code quality in CodeInsight.
          </p>
        </div>
        <button
          className="secondary-button repositories-refresh"
          type="button"
          onClick={loadRepositories}
          disabled={loading}
          aria-label="Refresh repositories"
          title="Refresh repositories"
        >
          <RefreshCw size={16} />
          Refresh
        </button>
      </div>

      <section className="repository-connect-card">
        <div className="repository-card-title">
          <span className="repository-icon"><FolderGit2 size={20} /></span>
          <div>
            <h2>Connect a repository</h2>
            <p>Enter the GitHub owner and repository name.</p>
          </div>
        </div>

        <form className="repository-add-form" onSubmit={handleAddRepository}>
          <label>
            GitHub owner
            <input
              value={owner}
              onChange={(event) => setOwner(event.target.value)}
              placeholder="e.g. octocat"
              autoComplete="off"
              maxLength={100}
            />
          </label>
          <label>
            Repository name
            <input
              value={repoName}
              onChange={(event) => setRepoName(event.target.value)}
              placeholder="e.g. Hello-World"
              autoComplete="off"
              maxLength={100}
            />
          </label>
          <button className="repository-add-button" type="submit" disabled={adding}>
            <Plus size={17} />
            {adding ? "Connecting..." : "Connect repository"}
          </button>
        </form>
        {formError && <p className="repository-message error">{formError}</p>}
        {success && <p className="repository-message success">{success}</p>}
        <p className="repository-hint">
          Example: for github.com/octocat/Hello-World, owner is <strong>octocat</strong>
          {" "}and repository name is <strong>Hello-World</strong>.
        </p>
      </section>

      <section className="repository-list-section">
        <div className="repository-list-heading">
          <div>
            <h2>My repositories</h2>
            <p>{repositories.length} connected</p>
          </div>
        </div>

        {pageError && <p className="repository-message error">{pageError}</p>}

        {loading ? (
          <div className="repository-empty-state">Loading repositories...</div>
        ) : repositories.length === 0 ? (
          <div className="repository-empty-state">
            <FolderGit2 size={32} />
            <h3>No repositories connected yet</h3>
            <p>Add a GitHub repository above to get started.</p>
          </div>
        ) : (
          <>
            <div className="repository-browser-toolbar">
              <label className="repository-search">
                <Search size={16} aria-hidden="true" />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(event) => setSearchQuery(event.target.value)}
                  placeholder="Search connected repositories"
                  aria-label="Search connected repositories"
                />
              </label>
            </div>
            {filteredRepositories.length > 0 ? (
              <div className="repository-list">
                {filteredRepositories.map((repo) => {
                  const isExpanded = expandedRepositoryId === repo.id;
                  const detailsId = `repository-details-${repo.id}`;

                  return (
                    <article className="repository-item" key={repo.id}>
                      <div className="repository-item-top">
                        <button
                          className="repository-item-main"
                          type="button"
                          aria-expanded={isExpanded}
                          aria-controls={detailsId}
                          onClick={() =>
                            setExpandedRepositoryId(
                              isExpanded ? null : repo.id
                            )
                          }
                        >
                          <span className="repository-icon">
                            <FolderGit2 size={19} />
                          </span>
                          <span className="repository-item-copy">
                            <span className="repository-item-name">
                              {repo.fullName}
                            </span>
                            <span className="repository-item-summary">
                              {repo.description || "No description provided."}
                            </span>
                            <span className="repository-meta">
                              <span>{repo.visibility || "repository"}</span>
                              <span>★ {repo.stargazersCount ?? 0}</span>
                            </span>
                          </span>
                          <span
                            className="repository-expand-icon"
                            aria-hidden="true"
                          >
                            {isExpanded ? (
                              <ChevronUp size={18} />
                            ) : (
                              <ChevronDown size={18} />
                            )}
                          </span>
                        </button>
                        <button
                          className="repository-remove-button"
                          type="button"
                          onClick={() =>
                            handleRemove(repo.id, repo.fullName)
                          }
                          aria-label={`Remove ${repo.fullName}`}
                          title="Remove repository"
                        >
                          <Trash2 size={17} />
                        </button>
                      </div>
                      <div
                        className="repository-details"
                        id={detailsId}
                        hidden={!isExpanded}
                      >
                        <div className="repository-detail">
                          <span>Owner</span>
                          <strong>{repo.owner || "Not available"}</strong>
                        </div>
                        <div className="repository-detail">
                          <span>Default branch</span>
                          <strong>
                            {repo.defaultBranch || "Not available"}
                          </strong>
                        </div>
                        <div className="repository-detail">
                          <span>Visibility</span>
                          <strong>{repo.visibility || "Not available"}</strong>
                        </div>
                        <div className="repository-detail">
                          <span>Stars</span>
                          <strong>{repo.stargazersCount ?? 0}</strong>
                        </div>
                        <div className="repository-detail">
                          <span>Connected</span>
                          <strong>
                            {formatConnectedDate(repo.connectedAt)}
                          </strong>
                        </div>
                        <button
                          className="repository-insights-button"
                          type="button"
                          onClick={() => handleLoadInsights(repo)}
                          disabled={insightsLoadingId === repo.id}
                        >
                          <BarChart3 size={15} />
                          {insightsLoadingId === repo.id ? "Loading insights..." : "View repository insights"}
                        </button>
                        {insights[repo.id] && (
                          <section className="repository-insights-panel" aria-label={`Insights for ${repo.fullName}`}>
                            <h3>Repository Insights</h3>
                            {insights[repo.id].trafficStatus === "AVAILABLE" ? (
                              <>
                                <p className="repository-insights-note">{insights[repo.id].trafficMessage}</p>
                                <div className="repository-insights-grid">
                                  <div><Eye size={16} /><span>Total views</span><strong>{insights[repo.id].views ?? 0}</strong></div>
                                  <div><Users size={16} /><span>Unique visitors</span><strong>{insights[repo.id].uniqueVisitors ?? 0}</strong></div>
                                  <div><GitFork size={16} /><span>Clones</span><strong>{insights[repo.id].clones ?? 0}</strong></div>
                                  <div><Users size={16} /><span>Unique cloners</span><strong>{insights[repo.id].uniqueCloners ?? 0}</strong></div>
                                </div>
                              </>
                            ) : (
                              <p className="repository-insights-unavailable">{insights[repo.id].trafficMessage}</p>
                            )}
                            <div className="repository-insights-grid repository-popularity-grid">
                              <div><span>Stars</span><strong>{insights[repo.id].stars ?? 0}</strong></div>
                              <div><span>Forks</span><strong>{insights[repo.id].forks ?? 0}</strong></div>
                              <div><span>Watchers</span><strong>{insights[repo.id].watchers ?? 0}</strong></div>
                            </div>
                            {insights[repo.id].dailyTraffic?.length > 0 && (
                              <div className="repository-traffic-history">
                                <h4>Saved daily traffic</h4>
                                <div className="repository-traffic-table-wrap">
                                  <table>
                                    <thead><tr><th>Date</th><th>Views</th><th>Unique</th><th>Clones</th></tr></thead>
                                    <tbody>{insights[repo.id].dailyTraffic.map((day) => (
                                      <tr key={day.date}><td>{day.date}</td><td>{day.views}</td><td>{day.uniqueVisitors}</td><td>{day.clones}</td></tr>
                                    ))}</tbody>
                                  </table>
                                </div>
                              </div>
                            )}
                          </section>
                        )}
                        {repo.htmlUrl && (
                          <a
                            className="repository-github-link"
                            href={repo.htmlUrl}
                            target="_blank"
                            rel="noreferrer"
                          >
                            Open on GitHub <ExternalLink size={13} />
                          </a>
                        )}
                      </div>
                    </article>
                  );
                })}
              </div>
            ) : (
              <div className="repository-empty-state">
                <Search size={24} />
                <p>No connected repositories match “{searchQuery}”.</p>
              </div>
            )}
          </>
        )}
      </section>
    </div>
  );
}
