import { useCallback, useEffect, useState } from "react";
import { ExternalLink, FolderGit2, Plus, RefreshCw, Trash2 } from "lucide-react";
import api from "../services/api";
import "./Repositories.css";

function getErrorMessage(error) {
  return (
    error?.response?.data?.message ||
    error?.response?.data?.error ||
    error?.response?.data?.detail ||
    "Something went wrong. Please try again."
  );
}

export default function Repositories() {
  const [owner, setOwner] = useState("");
  const [repoName, setRepoName] = useState("");
  const [repositories, setRepositories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [adding, setAdding] = useState(false);
  const [pageError, setPageError] = useState("");
  const [formError, setFormError] = useState("");
  const [success, setSuccess] = useState("");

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
      setOwner("");
      setRepoName("");
      setSuccess("Repository connected successfully.");
    } catch (error) {
      setFormError(getErrorMessage(error));
    } finally {
      setAdding(false);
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
      setSuccess(`${fullName} was removed from CodeInsight.`);
    } catch (error) {
      setPageError(getErrorMessage(error));
    }
  }

  return (
    <main className="repositories-page">
      <div className="repositories-heading">
        <div>
          <p className="repositories-eyebrow">GITHUB WORKSPACE</p>
          <h1>Repositories</h1>
          <p className="repositories-subtitle">
            Connect GitHub repositories to monitor development and code quality in CodeInsight.
          </p>
        </div>
        <button
          className="repositories-refresh"
          type="button"
          onClick={loadRepositories}
          disabled={loading}
          aria-label="Refresh repositories"
          title="Refresh repositories"
        >
          <RefreshCw size={17} />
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
          <div className="repository-list">
            {repositories.map((repo) => (
              <article className="repository-item" key={repo.id}>
                <div className="repository-item-main">
                  <span className="repository-icon"><FolderGit2 size={19} /></span>
                  <div className="repository-item-copy">
                    <a href={repo.htmlUrl} target="_blank" rel="noreferrer">
                      {repo.fullName} <ExternalLink size={13} />
                    </a>
                    <p>{repo.description || "No description provided."}</p>
                    <div className="repository-meta">
                      <span>{repo.visibility || "repository"}</span>
                      <span>Default branch: {repo.defaultBranch || "Not available"}</span>
                      <span>★ {repo.stargazersCount ?? 0}</span>
                    </div>
                  </div>
                </div>
                <button
                  className="repository-remove-button"
                  type="button"
                  onClick={() => handleRemove(repo.id, repo.fullName)}
                  aria-label={`Remove ${repo.fullName}`}
                  title="Remove repository"
                >
                  <Trash2 size={17} />
                </button>
              </article>
            ))}
          </div>
        )}
      </section>
    </main>
  );
}
