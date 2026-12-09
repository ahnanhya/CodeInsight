
import { useEffect, useState } from "react";
import { Bug, RefreshCw, Search } from "lucide-react";
import { getAllFindings } from "../services/api";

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

  const filteredFindings = findings.filter((finding) => {
    const text = [
      finding.issueType,
      finding.description,
      finding.fileName,
      finding.aiRecommendation,
    ].join(" ").toLowerCase();

    const matchesSearch = text.includes(search.toLowerCase());
    const matchesSeverity =
      severity === "ALL" || finding.severity === severity;

    return matchesSearch && matchesSeverity;
  });

  return (
    <div className="page-content">
      <div className="welcome-row">
        <div>
          <p className="eyebrow">STATIC CODE ANALYSIS</p>
          <h2>Code Findings</h2>
          <p className="muted">Explore issues identified in Java source code.</p>
        </div>

        <button className="secondary-button" onClick={loadFindings}>
          <RefreshCw size={16} /> Refresh
        </button>
      </div>

      <div className="filter-bar">
        <div className="search-input">
          <Search size={18} />
          <input
            placeholder="Search issue, file or description..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        <select value={severity} onChange={(e) => setSeverity(e.target.value)}>
          <option value="ALL">All severities</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
        </select>
      </div>

      {error && <div className="error-message">{error}</div>}

      <div className="findings-summary">
        <Bug size={19} />
        <span><strong>{filteredFindings.length}</strong> findings displayed</span>
      </div>

      {loading ? (
        <div className="empty-state">Loading findings...</div>
      ) : filteredFindings.length === 0 ? (
        <div className="empty-state">No matching findings found.</div>
      ) : (
        <div className="finding-list">
          {filteredFindings.map((finding) => (
            <article className="finding-card" key={finding.id}>
              <div className="finding-top">
                <div>
                  <span className="issue-type">{finding.issueType}</span>
                  <h3>{finding.description}</h3>
                </div>
                <span className={`severity ${String(finding.severity || "LOW").toLowerCase()}`}>
                  {finding.severity || "UNKNOWN"}
                </span>
              </div>

              <div className="finding-meta">
                <span>File: {finding.fileName || "—"}</span>
                <span>Line: {finding.lineNumber ?? "—"}</span>
                <span>Finding ID: {finding.id}</span>
              </div>

              {finding.aiRecommendation && (
                <div className="recommendation-preview">
                  <strong>AI Recommendation</strong>
                  <p>{finding.aiRecommendation}</p>
                </div>
              )}
            </article>
          ))}
        </div>
      )}
    </div>
  );
}

export default Findings;
