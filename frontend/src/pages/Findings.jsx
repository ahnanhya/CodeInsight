import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { Bug, RefreshCw, Search } from "lucide-react";
import {
  getMyRepositories,
  getRepositoryFindings,
} from "../services/api";
import { groupFindings } from "../utils/findingGroups";

function Findings() {
  const location = useLocation();
  const [findings, setFindings] = useState([]);
  const [repositories, setRepositories] = useState([]);
  const [selectedRepository, setSelectedRepository] = useState("ALL");
  const [search, setSearch] = useState(
    () => location.state?.globalSearch || ""
  );
  const [severity, setSeverity] = useState("ALL");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const fetchFindings = async (repositoryName, repositoryList) => {
    if (repositoryName === "ALL") {
      if (repositoryList.length === 0) {
        setFindings([]);
        return;
      }

      const responses = await Promise.all(
        repositoryList.map((repository) =>
          getRepositoryFindings(repository.fullName)
        )
      );

      setFindings(
        responses.flatMap((response) =>
          Array.isArray(response.data) ? response.data : []
        )
      );

      return;
    }

    const response = await getRepositoryFindings(repositoryName);

    setFindings(
      Array.isArray(response.data) ? response.data : []
    );
  };

  const loadInitialData = async () => {
    setLoading(true);
    setError("");

    try {
      const response = await getMyRepositories();

      const repositoryList = Array.isArray(response.data)
        ? response.data
        : [];

      setRepositories(repositoryList);

      await fetchFindings("ALL", repositoryList);
    } catch (err) {
      console.error("Unable to load repository findings:", err);
      setError(
        "Unable to load findings. Check that the backend is running."
      );
    } finally {
      setLoading(false);
    }
  };

  const loadFindings = async (
    repositoryName = selectedRepository
  ) => {
    setLoading(true);
    setError("");

    try {
      await fetchFindings(repositoryName, repositories);
    } catch (err) {
      console.error("Unable to load findings:", err);
      setError("Unable to load findings for this repository.");
      setFindings([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadInitialData();
  }, []);

  const handleRepositoryChange = (event) => {
    const repositoryName = event.target.value;

    setSelectedRepository(repositoryName);
    loadFindings(repositoryName);
  };

  const groupedFindings = groupFindings(findings);

  const filteredFindings = groupedFindings.filter((finding) => {
    const text = [
      finding.repositoryName,
      finding.language,
      finding.issueType,
      finding.description,
      finding.fileName,
    ]
      .join(" ")
      .toLowerCase();

    const matchesSearch = text.includes(search.toLowerCase());

    const matchesSeverity =
      severity === "ALL" || finding.severity === severity;

    return matchesSearch && matchesSeverity;
  });

  const occurrenceCount = filteredFindings.reduce(
    (total, finding) => total + finding.occurrenceCount,
    0
  );

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">STATIC CODE ANALYSIS</p>
          <h2>Code Findings</h2>
          <p className="muted">
            Automatically detected code quality issues from your
            connected repositories.
          </p>
        </div>

        <button
          className="secondary-button"
          onClick={() => loadFindings()}
          disabled={loading}
        >
          <RefreshCw size={16} />
          Refresh
        </button>
      </div>

      <div className="filter-bar">
        <div className="search-input">
          <Search size={18} />
          <input
            placeholder="Search issue, repository, file or description..."
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </div>

        <select
          value={selectedRepository}
          onChange={handleRepositoryChange}
        >
          <option value="ALL">All repositories</option>

          {repositories.map((repository) => (
            <option
              key={repository.id}
              value={repository.fullName}
            >
              {repository.fullName}
            </option>
          ))}
        </select>

        <select
          value={severity}
          onChange={(event) => setSeverity(event.target.value)}
        >
          <option value="ALL">All severities</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
        </select>
      </div>

      {error && (
        <div className="error-message">
          {error}
        </div>
      )}

      <div className="findings-summary">
        <Bug size={19} />

        <span>
          <strong>{filteredFindings.length}</strong> unique issue
          {filteredFindings.length === 1 ? "" : "s"}
          {" · "}
          {occurrenceCount} occurrence
          {occurrenceCount === 1 ? "" : "s"}
        </span>
      </div>

      {loading ? (
        <div className="empty-state">
          Loading findings...
        </div>
      ) : filteredFindings.length === 0 ? (
        <div className="empty-state">
          No findings are available for this repository yet.
          Background monitoring will populate this page after analysis.
        </div>
      ) : (
        <div className="finding-list">
          {filteredFindings.map((finding) => (
            <article
              className="finding-card"
              key={finding.groupKey}
            >
              <div className="finding-top">
                <div>
                  <span className="issue-type">
                    {finding.language || "LANGUAGE UNKNOWN"}
                    {" · "}
                    {finding.issueType}
                  </span>

                  <h3>{finding.description}</h3>
                </div>

                <span
                  className={`severity ${String(
                    finding.severity || "LOW"
                  ).toLowerCase()}`}
                >
                  {finding.severity || "UNKNOWN"}
                </span>
              </div>

              <div className="finding-meta">
                {finding.repositoryName && (
                  <span>
                    Repository: {finding.repositoryName}
                  </span>
                )}

                <span>
                  Language: {finding.language || "Not recorded"}
                </span>

                <span>
                  File: {finding.fileName || "—"}
                </span>

                <span>
                  {finding.occurrenceCount} occurrence
                  {finding.occurrenceCount === 1 ? "" : "s"}
                </span>
              </div>

              {finding.lineNumbers.length > 0 && (
                <details className="finding-occurrences">
                  <summary>View affected locations</summary>

                  <div className="finding-occurrence-details">
                    <p>
                      Lines: {finding.lineNumbers.join(", ")}
                    </p>
                  </div>
                </details>
              )}
            </article>
          ))}
        </div>
      )}
    </div>
  );
}

export default Findings;