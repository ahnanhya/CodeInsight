
import { useEffect, useState } from "react";
import { Bug, RefreshCw, Search } from "lucide-react";
import { getAllFindings } from "../services/api";
import { groupFindings } from "../utils/findingGroups";

function Findings() {
  const [findings, setFindings] = useState([]);
  const [search, setSearch] = useState("");
  const [severity, setSeverity] = useState("ALL");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadFindings = async () => {
    setLoading(true);
    setError("");

    try {
      const response = await getAllFindings();
      setFindings(Array.isArray(response.data) ? response.data : []);
    } catch (err) {
      setError("Unable to load findings. Check your API endpoint.");
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    loadFindings();
  }, []);

  const groupedFindings = groupFindings(findings);
  const filteredFindings = groupedFindings.filter((finding) => {
    const text = [
      finding.repositoryName,
      finding.language,
      finding.issueType,
      finding.description,
      finding.fileName,
    ].join(" ").toLowerCase();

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
            Repeated issues are grouped by repository and file. Expand a finding to view affected lines and pull requests.
          </p>
        </div>

        <button className="secondary-button" onClick={loadFindings}>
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
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        <select
          value={severity}
          onChange={(e) => setSeverity(e.target.value)}
        >
          <option value="ALL">All severities</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
        </select>
      </div>

      {error && <div className="error-message">{error}</div>}

      <div className="findings-summary">
        <Bug size={19} />
        <span>
          <strong>{filteredFindings.length}</strong> unique issue
          {filteredFindings.length === 1 ? "" : "s"}
          {" · "}
          {occurrenceCount} occurrence{occurrenceCount === 1 ? "" : "s"}
        </span>
      </div>

      {loading ? (
        <div className="empty-state">Loading findings...</div>
      ) : filteredFindings.length === 0 ? (
        <div className="empty-state">No matching findings found.</div>
      ) : (
        <div className="finding-list">
          {filteredFindings.map((finding) => (
            <article className="finding-card" key={finding.groupKey}>
              <div className="finding-top">
                <div>
                  <span className="issue-type">
                    {finding.language || "LANGUAGE UNKNOWN"} · {finding.issueType}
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
                  <span>Repository: {finding.repositoryName}</span>
                )}
                <span>Language: {finding.language || "Not recorded"}</span>
                <span>File: {finding.fileName || "—"}</span>
                <span>
                  {finding.occurrenceCount} occurrence
                  {finding.occurrenceCount === 1 ? "" : "s"}
                </span>
                {finding.pullRequestNumbers.length > 0 && (
                  <span>
                    Across {finding.pullRequestNumbers.length} pull request
                    {finding.pullRequestNumbers.length === 1 ? "" : "s"}
                  </span>
                )}
              </div>
              {(finding.lineNumbers.length > 0 ||
                finding.pullRequestNumbers.length > 0) && (
                <details className="finding-occurrences">
                  <summary>View locations and pull requests</summary>
                  <div className="finding-occurrence-details">
                    {finding.lineNumbers.length > 0 && (
                      <p>
                        Lines: {finding.lineNumbers.join(", ")}
                      </p>
                    )}
                    {finding.pullRequestNumbers.length > 0 && (
                      <p>
                        Pull requests:{" "}
                        {finding.pullRequestNumbers
                          .map((number) => `#${number}`)
                          .join(", ")}
                      </p>
                    )}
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
